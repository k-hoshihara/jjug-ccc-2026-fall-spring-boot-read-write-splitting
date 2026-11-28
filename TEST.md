# テスト一覧

各テストが何を確かめているか、OR マッパーごとにどうなるかをまとめる。  
実行前に `docker compose -f compose.yml up -d` でデータベースを起動しておくこと。  

`mybatis/`、`jpa/`、`jooq/` の 3 つのプロジェクトは、同じ名前で同じ項目のテストを持つ。  
各プロジェクトのディレクトリで実行する。  

```
cd mybatis
./gradlew test
```

データベースは MySQL 8.4 と PostgreSQL 18 の両方で同じテストを実行する。  
接続先は `SELECT @@read_only`（MySQL）と `SELECT pg_is_in_recovery()`（PostgreSQL）で判定する。  

---

## MySqlRoutingIntegrationTest / PostgresRoutingIntegrationTest

`LazyConnectionDataSourceProxy` を使う通常の構成で、振り分けが機能することを確かめる。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 正常系 #1 | readOnly を指定したトランザクションの接続先 | Reader | Reader | Reader |
| 正常系 #2 | readOnly を指定しないトランザクションの接続先 | Writer | Writer | Writer |
| 正常系 #3 | readOnly を指定しなければ、参照してから登録と更新ができる | 成立 | 成立 | 成立 |
| 異常系 #1 | readOnly を指定したトランザクションで書き込んだときの現れ方 | **例外** | **例外なし** | **例外** |
| 正常系 #4 | 振り分けた接続先が `datasource.routing{node=reader}` に記録される | 記録 | 記録 | 記録 |
| 正常系 #5 | トランザクションマネージャの型 | `JdbcTransactionManager` | `JpaTransactionManager` | `JdbcTransactionManager` |

正常系 #1 と #2 は 3 つとも同じ結果になる。  
どれも同じ構成の `RoutingDataSource` からコネクションを取得するからである。  
トランザクションマネージャが `JdbcTransactionManager`（`DataSourceTransactionManager` のサブクラス）でも `JpaTransactionManager` でも、結果は変わらない。  

異常系 #1 で 3 つの差が出る。  

| OR マッパー | MySQL での結果 | PostgreSQL での結果 |
| --- | --- | --- |
| MyBatis | `TransientDataAccessResourceException` | `UncategorizedSQLException` |
| jOOQ | `TransientDataAccessResourceException` | `DataAccessException` |
| JPA | 例外は発生しない | 例外は発生しない |

いずれも Writer 側に行は残らない。書き込みが成立していないのは 3 つとも同じである。  

**JPA だけ例外が出ない。**  
readOnly を指定したトランザクションでは Hibernate の FlushMode が MANUAL になり、
`persist` もダーティチェックもフラッシュされないまま終わる。  
INSERT 文を送る MyBatis や jOOQ は、送った時点で拒否されて例外になる。  
この結果は、エンティティの ID をアプリケーションで指定している場合のものである。  
ID の生成が IDENTITY なら、`persist` の時点で INSERT 文が送られる。  

運用上は JPA のほうが危うい。失敗が例外として現れないため、
`@Transactional(readOnly = true)` を付け誤ったことに気付けない。  

運用ではメトリクスの `datasource.routing` を Datadog や Prometheus に送り、reader の比率を監視する。  
振り分けが壊れても例外は出ないため、比率の変化が手がかりになる。  

---

## MySqlWithoutLazyProxyIntegrationTest / PostgresWithoutLazyProxyIntegrationTest

`app.datasource.lazy=false` を指定し、`LazyConnectionDataSourceProxy` を使わない構成で実行する。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 異常系 #1 | readOnly を指定したときの接続先 | Writer | Writer | Writer |
| 正常系 #1 | readOnly を指定しないときの接続先 | Writer | Writer | Writer |
| 異常系 #2 | readOnly のトランザクションで Reader のプールから取得された回数 | 0 | 0 | 0 |
| 異常系 #3 | readOnly のトランザクションで書き込んだときの現れ方 | 例外 | 例外なし | 例外 |

3 つとも Reader に振り分けられず、例外も出ない。  
`determineCurrentLookupKey()` が呼ばれるのは、トランザクションマネージャの `doBegin()` がコネクションを取得する時点である。  
readOnly の指定が `TransactionSynchronizationManager` に設定される `prepareSynchronization()` は、それより後に呼ばれる。  

異常系 #2 は HikariCP のメトリクス `hikaricp.connections.acquire` を `pool` タグで分けて数えている。  
Reader のプールからは一度もコネクションが貸し出されない。  

異常系 #3 の例外とメッセージは、`RoutingIntegrationTest` の異常系 #1 と同じになる。  
接続先が Writer でも、Spring が `Connection#setReadOnly(true)` を呼ぶからである。  

---

### 拒否している主体について

MySQL のメッセージ `Connection is read-only. Queries leading to data modification are not allowed` は
Connector/J がクライアント側で出している。  
Connector/J は `setReadOnly(true)` を受けてサーバに `SET SESSION TRANSACTION READ ONLY` も送るが、
INSERT 文はサーバに送る前に拒否する。  
PostgreSQL の `cannot execute INSERT in a read-only transaction` はサーバ側が出している。  

いずれも Spring が readOnly のトランザクションで `Connection#setReadOnly(true)` を呼ぶことに起因する。  
レプリカに接続しているから拒否されたのではない。  
振り分けの有無にかかわらず、readOnly のトランザクションで書き込めば同じ結果になる。  

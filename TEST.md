# テスト一覧

各テストが何を確かめているか、OR マッパーごとにどうなるかをまとめる。  
実行前に `docker compose -f compose.yml up -d` でデータベースを起動しておくこと。  

```
./gradlew test
```

対象は MyBatis、JPA（Hibernate）、jOOQ の 3 つ。  
データベースは MySQL 8.4 と PostgreSQL 18 の両方で同じテストを実行する。  

---

## ModularityTests

Spring Modulith によるモジュール構成の検証。データベースは使わない。  

| # | 確かめること |
| --- | --- |
| 正常系 #1 | `mybatis` / `jpa` / `jooq` が互いに依存せず、共通部品の `routing` にのみ依存すること |
| 正常系 #2 | モジュール構成を出力する |

---

## MySqlRoutingIntegrationTest / PostgresRoutingIntegrationTest

`LazyConnectionDataSourceProxy` を有効にした通常の構成で、振り分けが効くことを確かめる。  
接続先は `SELECT @@read_only`（MySQL）と `SELECT pg_is_in_recovery()`（PostgreSQL）で判定する。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 正常系 #1 | readOnly を指定したトランザクションの接続先 | Reader | Reader | Reader |
| 正常系 #2 | readOnly を指定しないトランザクションの接続先 | Writer | Writer | Writer |

3 つとも同じ結果になる。差し込み先が同じ `AbstractRoutingDataSource` だからである。  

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
`determineCurrentLookupKey()` が呼ばれるのがコネクション取得の時点であり、
readOnly の指定が判定に伝わるより前だからである。  

異常系 #2 は HikariCP のメトリクス `hikaricp.connections.acquire` を `pool` タグで分けて数えている。  
Reader のプールからは一度もコネクションが貸し出されない。  

異常系 #3 の例外とメッセージは、`LazyConnectionDataSourceProxy` を使う構成で `UpsertIntegrationTest` を実行した場合と同じになる。  
接続先が Writer でも、Spring が `Connection#setReadOnly(true)` を呼ぶからである。  

セッションで述べている「この2つを設定するだけでは機能しない」状態にあたる。  

---

## MySqlJooqConnectionProviderTest / PostgresJooqConnectionProviderTest

`LazyConnectionDataSourceProxy` を使わない構成で、jOOQ だけ `ConnectionProvider` に差し替える。  
`app.datasource.lazy=false` と `app.jooq.connection-provider=routing` を指定する。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 正常系 #1 | readOnly を指定したときの jOOQ の接続先 | — | — | Reader |
| 正常系 #2 | 同じ構成での MyBatis と JPA の接続先 | Writer | Writer | — |

**同じアプリケーションの中で、jOOQ だけが振り分けに成功する。**  
jOOQ は `ConnectionProvider#acquire()` をクエリ実行の直前に呼ぶため、
その時点では readOnly の指定がすでに判定に伝わっている。  
DataSource を差し替える MyBatis と JPA は、コネクション取得のタイミングに縛られる。  

差し込み先の違いが結果の違いとして現れる箇所である。  

---

## MySqlUpsertIntegrationTest / PostgresUpsertIntegrationTest

「参照して、無ければ登録、有れば更新」という形を、トランザクション属性を変えて実行する。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 正常系 #1 | readOnly を指定しなければ登録と更新が成立する | 成立 | 成立 | 成立 |
| 異常系 #1 | readOnly を指定したときの現れ方 | **例外** | **例外なし** | **例外** |

正常系 #1 では、参照も更新も Writer に向かうため、そのまま成立する。  
このケースでは readOnly を指定しないことが答えになる。  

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

運用上は JPA のほうが危うい。失敗が例外として現れないため、
`@Transactional(readOnly = true)` を付け誤ったことに気付けない。  

---

## MySqlApiIntegrationTest / PostgresApiIntegrationTest

API 経由で同じことを確かめる。実際の利用形態に近い形での確認にあたる。  

| # | 確かめること | MyBatis | JPA | jOOQ |
| --- | --- | --- | --- | --- |
| 正常系 #1 | `GET /api/nodes/read-only` の接続先 | Reader | Reader | Reader |
| 正常系 #2 | `GET /api/nodes/read-write` の接続先 | Writer | Writer | Writer |
| 正常系 #3 | `POST /api/items/{id}` で登録できる | 成立 | 成立 | 成立 |
| 異常系 #1 | `POST /api/items/{id}/read-only` の結果 | 例外 | 例外なし | 例外 |

---

## RoutingMetricsIntegrationTest

振り分けの成否をメトリクスから観測できることを確かめる。  

| # | 確かめること |
| --- | --- |
| 正常系 #1 | readOnly のトランザクションを実行すると `datasource.routing{node=reader}` が増えること |

運用ではこの値を Datadog や Prometheus に送り、reader の比率を監視する。  
振り分けが壊れても例外は出ないため、比率の変化が唯一の手がかりになる。  

---

### 拒否している主体について

MySQL のメッセージ `Connection is read-only. Queries leading to data modification are not allowed` は
Connector/J がクライアント側で出している。  
PostgreSQL の `cannot execute INSERT in a read-only transaction` はサーバ側が出している。  

いずれも Spring が readOnly のトランザクションで `Connection#setReadOnly(true)` を呼ぶことに起因する。  
レプリカに接続しているから拒否されたのではない。  
振り分けの有無にかかわらず、readOnly のトランザクションで書き込めば同じ結果になる。  

この区別は、当日に説明を誤りやすい箇所である。  

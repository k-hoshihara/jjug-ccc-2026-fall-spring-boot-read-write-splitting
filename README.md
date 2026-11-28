# jjug-ccc-2026-fall-spring-boot-read-write-splitting

JJUG CCC 2026 Fall「Spring Boot でのリードレプリカ振り分け、実装と運用の勘所」のサンプルコード。  

Spring Boot でのリードレプリカ振り分け（Reader/Writer 振り分け）の実装サンプル。  
`@Transactional(readOnly = true)` と `AbstractRoutingDataSource` と `LazyConnectionDataSourceProxy` を組み合わせる。  

## 構成

OR マッパーごとに、単独で動く Gradle プロジェクトに分けている。  
使っている OR マッパーのディレクトリだけを読めばよい。  

| ディレクトリ | 内容 |
| --- | --- |
| `mybatis/` | MyBatis での実装 |
| `jpa/` | JPA（Hibernate）での実装 |
| `jooq/` | jOOQ での実装 |
| `compose.yml`、`docker/` | 検証用のデータベース。3 つのプロジェクトで共通 |

各プロジェクトの `com.example.replica.routing` パッケージが、自分のアプリケーションに組み込む部品である。  
3 つのプロジェクトで、あえて同じ内容をコピーしている。  
1 つのディレクトリを読めば、他のディレクトリを参照せずに全体が分かるようにするためである。  

| クラス | 役割 |
| --- | --- |
| `RoutingDataSource` | 進行中のトランザクションが readOnly かどうかで接続先を決める `AbstractRoutingDataSource` |
| `RoutingDataSourceConfig` | Writer と Reader の DataSource を作り、`RoutingDataSource` を `LazyConnectionDataSourceProxy` の委譲先に指定して `@Primary` で登録する |
| `ReplicationProperties` | 接続先の設定（`app.datasource.*`） |
| `DataSourceKey` | 接続先を表す列挙型 |

OR マッパー側に、振り分けのための設定はない。  
`@Primary` の DataSource を登録すると、Spring Boot の自動構成がそれを OR マッパーに渡す。  
各 OR マッパーのパッケージ（`com.example.replica.mybatis` など）は検証用のコードであり、組み込むときは不要である。  

## 動作環境

| | 内容 |
| --- | --- |
| Java | 25 |
| Spring Boot | 4.1.3 |
| ビルド | Gradle 9.7 |
| 整形 | Spotless |
| データベース | MySQL 8.4、PostgreSQL 18 |

## 実行

データベースを起動する。  

```
docker compose -f compose.yml up -d
```

MySQL はプライマリ 13306、レプリカ 13307。  
PostgreSQL はプライマリ 15432、レプリカ 15433。  
`mysql-replication-setup` はレプリケーションを開始する一度きりのコンテナで、実行後に終了する。  

使っている OR マッパーのディレクトリでテストを実行する。  

```
cd mybatis
./gradlew test
```

各テストが確かめていることは [`TEST.md`](TEST.md) を参照。  

## 接続先の確かめ方

振り分けは機能していなくても例外が出ない。  
データベースに問い合わせて、いま接続している先を確かめる。  

| データベース | 問い合わせ | レプリカのときの値 |
| --- | --- | --- |
| MySQL | `SELECT @@read_only` | `1` |
| PostgreSQL | `SELECT pg_is_in_recovery()` | `true` |

## LazyConnectionDataSourceProxy を使わない構成

`app.datasource.lazy` を `false` にすると、`RoutingDataSource` をそのまま DataSource として使う。  
このとき readOnly を指定しても Writer に接続される。  

## 振り分けを観測する手段

振り分けは機能していなくても例外が出ない。運用では次の 3 つで観測する。  

- **振り分けのメトリクス**：`RoutingDataSource` が接続先を決めるたびに `datasource.routing` を数える。`node` タグに `writer` か `reader` が入る。Reader の比率が下がったときに、振り分けが機能しなくなったことに気付ける
- **コネクションプールのメトリクス**：Writer と Reader でプール名を分けてあるため、`hikaricp.connections.acquire` などが `pool` タグ付きで記録される。追加の実装なしで得られる
- **ログ**：`com.example.replica.routing` を DEBUG にすると、コネクションを取得するたびに選んだ接続先を出力する

## データベース側のログで確認する

アプリケーションのアサーションを使わず、データベースに届いたクエリで振り分けを確認できる。  

```
# PostgreSQL
for c in replica-routing-postgres-primary-1 replica-routing-postgres-replica-1; do
  docker exec $c psql -U postgres -c "ALTER SYSTEM SET log_statement='all';"
  docker exec $c psql -U postgres -c "SELECT pg_reload_conf();"
done
docker logs replica-routing-postgres-replica-1 2>&1 | grep 'pg_is_in_recovery'

# MySQL
for c in replica-routing-mysql-primary-1 replica-routing-mysql-replica-1; do
  docker exec $c mysql -uroot -proot -e "SET GLOBAL general_log=ON; SET GLOBAL log_output='TABLE';"
done
docker exec replica-routing-mysql-replica-1 mysql -uroot -proot -e "SELECT argument FROM mysql.general_log WHERE argument LIKE '%read_only%';"
```

MySQL の一般ログに出る `SELECT @@session.transaction_read_only` は Connector/J が接続時に送るものであり、アプリケーションのクエリではない。  

## 整形

```
./gradlew spotlessApply
```

## ライセンス

[MIT License](LICENSE)

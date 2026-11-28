# jjug-ccc-2026-fall-spring-boot-read-write-splitting

JJUG CCC 2026 Fall「Spring Boot でのリードレプリカ振り分け、実装と運用の勘所」のサンプルコード。  

Reader/Writer 振り分けの実装サンプル。  
MyBatis、JPA（Hibernate）、jOOQ の 3 つで、同じ振り分けが同じように効くことを確かめる。  

## 構成

| | 内容 |
| --- | --- |
| Java | 25 |
| Spring Boot | 4.1.3 |
| ビルド | Gradle 9.7 |
| モジュール構成の検証 | Spring Modulith 2.1.1 |
| 整形 | Spotless |
| データベース | MySQL 8.4、PostgreSQL 18 |

## モジュール

Spring Modulith のモジュールとして分けている。  

| モジュール | 役割 |
| --- | --- |
| `routing` | 振り分けの共通部品。OR マッパーに依存しない |
| `mybatis` | MyBatis での実装 |
| `jpa` | JPA（Hibernate）での実装 |
| `jooq` | jOOQ での実装。`ConnectionProvider` を使う別解も置いている |

`mybatis` / `jpa` / `jooq` は `routing` に依存するが、互いには依存しない。  
`ModularityTests` がこれを検証する。  

## 起動

```
docker compose -f compose.yml up -d
```

MySQL はプライマリ 13306、レプリカ 13307。  
PostgreSQL はプライマリ 15432、レプリカ 15433。  

`mysql-replication-setup` はレプリケーションを開始する一度きりのコンテナで、実行後に終了する。  

## 接続先の確かめ方

振り分けは効いていなくても例外が出ない。  
データベースに問い合わせて、いま繋がっている先を確かめる。  

| データベース | 問い合わせ | レプリカのときの値 |
| --- | --- | --- |
| MySQL | `SELECT @@read_only` | `1` |
| PostgreSQL | `SELECT pg_is_in_recovery()` | `true` |

`NodeInspector` が OR マッパーごとにこれを実行する。  

## 遅延させない構成

`app.datasource.lazy` を `false` にすると `LazyConnectionDataSourceProxy` を外せる。  
このとき readOnly を指定しても Writer に接続される。  

## テスト

```
docker compose -f compose.yml up -d
./gradlew test
```

各テストが何を確かめているかは [`TEST.md`](TEST.md) を参照。  
OR マッパーごとに結果が変わる箇所も、そちらに表でまとめている。  

## API から確かめる

```
./gradlew bootRun --args='--spring.profiles.active=postgres'
```

| メソッド | パス | 内容 |
| --- | --- | --- |
| GET | `/api/nodes/read-only` | readOnly を指定したトランザクションでの接続先 |
| GET | `/api/nodes/read-write` | readOnly を指定しないトランザクションでの接続先 |
| POST | `/api/items/{id}?name=xxx` | 参照してから登録または更新する |
| POST | `/api/items/{id}/read-only?name=xxx` | 同じ処理を readOnly のトランザクションで行う |

```
curl -s localhost:8080/api/nodes/read-only
# [{"mapper":"jOOQ","node":"READER"},{"mapper":"JPA","node":"READER"},{"mapper":"MyBatis","node":"READER"}]

curl -s -X POST 'localhost:8080/api/items/1/read-only?name=created'
# JPA だけ outcome が「例外は発生しない」になり、storedName は 3 つとも null
```

## アプリケーション側で振り分けを観測する

振り分けは効いていなくても例外が出ない。運用では次の 3 つで観測する。  

### メトリクス（監視の本命）

`RoutingDataSource` が接続先を決めるたびに `datasource.routing` を数える。  
`node` タグに `writer` / `reader` が入る。  

```
curl -s localhost:8080/actuator/metrics/datasource.routing?tag=node:reader
```

Datadog や Prometheus にはこれを送る。  
**reader の比率が下がったときに、振り分けが効かなくなったことに気付ける。**  
振り分けを入れた直後だけでなく、バージョンアップのあとに壊れる場合があるため、継続して見る値になる。  

### コネクションプールのメトリクス

writer / reader でプール名を分けてあるため、Actuator が `pool` タグ付きで公開する。  

```
curl -s 'localhost:8080/actuator/metrics/hikaricp.connections.active?tag=pool:reader'
```

追加の実装なしで得られる。reader プールがまったく使われていなければ振り分けが効いていない。  

### ログ

```yaml
logging:
  level:
    com.example.replica.routing: DEBUG
```

コネクションを取得するたびに、選んだ接続先を出力する。  
量が多いため、常時ではなく調査時に使う。  

## データベース側のログで確認する

アプリケーションのアサーションを使わず、データベースに届いたクエリで振り分けを確認できる。  

記録を有効にする。  

```
# PostgreSQL
for c in samples-postgres-primary-1 samples-postgres-replica-1; do
  docker exec $c psql -U postgres -c "ALTER SYSTEM SET log_statement='all';"
  docker exec $c psql -U postgres -c "SELECT pg_reload_conf();"
done

# MySQL
for c in samples-mysql-primary-1 samples-mysql-replica-1; do
  docker exec $c mysql -uroot -proot -e "SET GLOBAL general_log=ON; SET GLOBAL log_output='FILE';"
done
```

テストを実行したあと、届いたクエリを数える。  

```
# PostgreSQL
docker logs samples-postgres-replica-1 2>&1 | grep 'pg_is_in_recovery'
docker logs samples-postgres-primary-1 2>&1 | grep 'pg_is_in_recovery'

# MySQL（general_log_file の場所は SELECT @@general_log_file で確認する）
docker exec samples-mysql-replica-1 grep 'read_only' /var/lib/mysql/*.log
```

`RoutingIntegrationTest` を実行すると、readOnly を指定したテストで 3 件がレプリカに、
指定しないテストで 3 件がプライマリに届く。  
3 件はそれぞれ MyBatis、JPA、jOOQ にあたる。  

MySQL の一般ログに出る `SELECT @@session.transaction_read_only` は
Connector/J が接続時に投げるものであり、アプリケーションのクエリではない。  

## 整形

```
./gradlew spotlessApply
```

## ライセンス

[MIT License](LICENSE)

# JPA

JPA でのリードレプリカ振り分けのサンプル。
[リポジトリの README](../README.md) の手順でデータベースを起動してから実行する。

## 読むところ

| パッケージ | 内容 |
| --- | --- |
| `com.example.replica.routing` | 自分のアプリケーションに組み込む部品。3 つのプロジェクトで同じ内容 |
| `com.example.replica.jpa` | 振り分けを検証するためのコード。組み込むときは不要 |

JPA 側に、振り分けのための設定はない。
`RoutingDataSourceConfig` が `@Primary` の DataSource を登録すると、Spring Boot の自動構成がそれを JPA に渡す。
トランザクションマネージャは、Spring Boot が自動構成する `JpaTransactionManager` である。

## テスト

```
./gradlew test
```

| テスト | 構成 |
| --- | --- |
| `MySqlRoutingIntegrationTest` / `PostgresRoutingIntegrationTest` | `LazyConnectionDataSourceProxy` を使う構成 |
| `MySqlWithoutLazyProxyIntegrationTest` / `PostgresWithoutLazyProxyIntegrationTest` | `LazyConnectionDataSourceProxy` を使わない構成（`app.datasource.lazy=false`） |

各テストが確かめていることは [TEST.md](../TEST.md) を参照。

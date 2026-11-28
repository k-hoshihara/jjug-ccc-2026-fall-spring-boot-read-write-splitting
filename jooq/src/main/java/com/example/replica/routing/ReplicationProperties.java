package com.example.replica.routing;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 更新用と参照用の接続設定。
 *
 * @param writer プライマリの接続情報
 * @param reader リードレプリカの接続情報
 * @param lazy コネクションの取得を最初のクエリまで遅延させるかどうか。
 *     false にすると振り分けが機能しなくなることを確認できる
 */
@ConfigurationProperties(prefix = "app.datasource")
public record ReplicationProperties(Node writer, Node reader, @DefaultValue("true") boolean lazy) {

    /**
     * 接続先ひとつ分の設定。
     *
     * @param url JDBC URL
     * @param username 接続ユーザー
     * @param password 接続パスワード
     */
    public record Node(String url, String username, String password) {}
}

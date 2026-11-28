package com.example.replica.mybatis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;

/**
 * MyBatis から、いま接続しているのがプライマリかレプリカかを問い合わせる。
 *
 * <p>MyBatis-Spring の SqlSessionTemplate は進行中のトランザクションのコネクションを使い、
 * そのコネクションは DataSource から取得される。
 * MyBatis 側に振り分けのための設定は要らない。
 */
@Component
public class MyBatisNodeInspector {

    private final NodeMapper mapper;
    private final String database;

    public MyBatisNodeInspector(NodeMapper mapper, @Value("${app.database}") String database) {
        this.mapper = mapper;
        this.database = database;
    }

    /** 現在の接続先を返す。 */
    public DataSourceKey currentNode() {
        if (database.equals("mysql")) {
            return NodeMarker.of(mapper.mysqlReadOnly());
        }
        return NodeMarker.of(mapper.postgresInRecovery());
    }
}

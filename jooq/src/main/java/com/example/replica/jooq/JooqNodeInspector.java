package com.example.replica.jooq;

import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;

/**
 * jOOQ から、いま接続しているのがプライマリかレプリカかを問い合わせる。
 *
 * <p>Spring Boot が組み立てる DSLContext は、DataSource からコネクションを取得する。
 * jOOQ 側に振り分けのための設定は要らない。
 */
@Component
public class JooqNodeInspector {

    private final DSLContext dsl;
    private final String nodeQuery;

    public JooqNodeInspector(DSLContext dsl, @Value("${app.node-query}") String nodeQuery) {
        this.dsl = dsl;
        this.nodeQuery = nodeQuery;
    }

    /** 現在の接続先を返す。 */
    public DataSourceKey currentNode() {
        Object marker = dsl.resultQuery(nodeQuery).fetchOne(0);
        return NodeMarker.of(marker);
    }
}

package com.example.replica.jooq;

import org.jooq.DSLContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.NodeInspector;
import com.example.replica.routing.NodeMarker;

/**
 * jOOQ から接続先を確かめる。
 *
 * <p>既定では Spring Boot が組み立てた DSLContext がそのまま使われ、
 * コネクションは AbstractRoutingDataSource から取得される。
 * つまり MyBatis や JPA と同じ差し込み先で動く。
 *
 * <p>jOOQ にはこれとは別に {@link org.jooq.ConnectionProvider} という差し込み先があり、
 * DataSource を経由せずに接続先を選ぶこともできる。{@link RoutingConnectionProvider} を参照。
 */
@Component
public class JooqNodeInspector implements NodeInspector {

    private final DSLContext dsl;
    private final String nodeQuery;

    public JooqNodeInspector(DSLContext dsl, @Value("${app.node-query}") String nodeQuery) {
        this.dsl = dsl;
        this.nodeQuery = nodeQuery;
    }

    @Override
    public String name() {
        return "jOOQ";
    }

    @Override
    public DataSourceKey currentNode() {
        Object marker = dsl.resultQuery(nodeQuery).fetchOne(0);
        return NodeMarker.of(marker);
    }
}

package com.example.replica.mybatis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.NodeInspector;
import com.example.replica.routing.NodeMarker;

/**
 * MyBatis から接続先を確かめる。
 *
 * <p>MyBatis-Spring の SqlSessionTemplate は進行中のトランザクションに束縛され、
 * コネクションは DataSource から取得される。
 * したがって振り分けの差し込み先は Spring JDBC と同じく AbstractRoutingDataSource になる。
 */
@Component
public class MyBatisNodeInspector implements NodeInspector {

    private final NodeMapper mapper;
    private final String database;

    public MyBatisNodeInspector(NodeMapper mapper, @Value("${app.database}") String database) {
        this.mapper = mapper;
        this.database = database;
    }

    @Override
    public String name() {
        return "MyBatis";
    }

    @Override
    public DataSourceKey currentNode() {
        if (database.equals("mysql")) {
            return NodeMarker.of(mapper.mysqlReadOnly());
        }
        return NodeMarker.of(mapper.postgresInRecovery());
    }
}

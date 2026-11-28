package com.example.replica.jpa;

import jakarta.persistence.EntityManager;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.NodeInspector;
import com.example.replica.routing.NodeMarker;

/**
 * JPA から接続先を確かめる。
 *
 * <p>差し込み先は MyBatis と同じく AbstractRoutingDataSource である。
 * ただし JPA では Open Session in View と FlushMode が絡むため、考慮する点が増える。
 * readOnly を指定したトランザクションでは Hibernate の FlushMode が MANUAL になり、
 * 変更の書き戻しが行われない。
 */
@Component
public class JpaNodeInspector implements NodeInspector {

    private final EntityManager entityManager;
    private final String nodeQuery;

    public JpaNodeInspector(EntityManager entityManager, @Value("${app.node-query}") String nodeQuery) {
        this.entityManager = entityManager;
        this.nodeQuery = nodeQuery;
    }

    @Override
    public String name() {
        return "JPA";
    }

    @Override
    public DataSourceKey currentNode() {
        Object marker = entityManager.createNativeQuery(nodeQuery).getSingleResult();
        return NodeMarker.of(marker);
    }
}

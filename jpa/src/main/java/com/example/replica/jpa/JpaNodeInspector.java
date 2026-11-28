package com.example.replica.jpa;

import jakarta.persistence.EntityManager;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.example.replica.routing.DataSourceKey;

/**
 * JPA から、いま接続しているのがプライマリかレプリカかを問い合わせる。
 *
 * <p>Hibernate は DataSource からコネクションを取得する。
 * JPA 側に振り分けのための設定は要らない。
 */
@Component
public class JpaNodeInspector {

    private final EntityManager entityManager;
    private final String nodeQuery;

    public JpaNodeInspector(EntityManager entityManager, @Value("${app.node-query}") String nodeQuery) {
        this.entityManager = entityManager;
        this.nodeQuery = nodeQuery;
    }

    /** 現在の接続先を返す。 */
    public DataSourceKey currentNode() {
        Object marker = entityManager.createNativeQuery(nodeQuery).getSingleResult();
        return NodeMarker.of(marker);
    }
}

package com.example.replica.jpa;

import java.util.Optional;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Component;

import com.example.replica.routing.ItemStore;

/**
 * JPA での「参照してから登録または更新」。
 *
 * <p>更新はダーティチェックに任せ、登録は persist で行う。JPA の書き方としては素直である。
 *
 * <p>readOnly を指定したトランザクションでは、Hibernate の FlushMode が MANUAL になる。
 * その結果 persist もダーティチェックもフラッシュされず、例外が出ないまま書き込みが消える。
 * INSERT 文を送る MyBatis や jOOQ とは、失敗の現れ方が異なる。
 */
@Component
public class JpaItemStore implements ItemStore {

    private final EntityManager entityManager;

    public JpaItemStore(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public String name() {
        return "JPA";
    }

    @Override
    public Optional<String> find(long id) {
        Item item = entityManager.find(Item.class, id);
        if (item == null) {
            return Optional.empty();
        }
        return Optional.of(item.getName());
    }

    @Override
    public void upsert(long id, String value) {
        Item item = entityManager.find(Item.class, id);
        if (item == null) {
            Item created = new Item();
            created.setId(id);
            created.setName(value);
            entityManager.persist(created);
            return;
        }
        item.setName(value);
    }
}

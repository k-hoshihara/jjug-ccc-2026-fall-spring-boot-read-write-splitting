package com.example.replica.jpa;

import java.util.Optional;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Component;

/**
 * JPA での「参照してから登録または更新」。
 *
 * <p>更新はダーティチェックに任せ、登録は persist で行う。
 *
 * <p>readOnly のトランザクションでは Hibernate の FlushMode が MANUAL になり、
 * persist もダーティチェックもフラッシュされない。INSERT 文や UPDATE 文が送信されないため、
 * 例外が出ないまま書き込みが反映されない。
 * この挙動は、ID をアプリケーションで指定する {@link Item} を前提にしている。
 */
@Component
public class JpaItemStore {

    private final EntityManager entityManager;

    public JpaItemStore(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** id に対応する名前を返す。無ければ空。 */
    public Optional<String> find(long id) {
        Item item = entityManager.find(Item.class, id);
        if (item == null) {
            return Optional.empty();
        }
        return Optional.of(item.getName());
    }

    /** id が無ければ登録し、有れば更新する。 */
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

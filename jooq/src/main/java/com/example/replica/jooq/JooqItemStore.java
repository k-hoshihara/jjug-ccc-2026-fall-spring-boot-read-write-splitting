package com.example.replica.jooq;

import java.util.Optional;

import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/**
 * jOOQ での「参照してから登録または更新」。
 *
 * <p>INSERT 文や UPDATE 文をそのまま送信するため、readOnly のトランザクションでは
 * 送信した時点で拒否され、例外が発生する。
 */
@Component
public class JooqItemStore {

    private final DSLContext dsl;

    public JooqItemStore(DSLContext dsl) {
        this.dsl = dsl;
    }

    /** id に対応する名前を返す。無ければ空。 */
    public Optional<String> find(long id) {
        String name = dsl.resultQuery("SELECT name FROM item WHERE id = ?", id).fetchOne(0, String.class);
        return Optional.ofNullable(name);
    }

    /** id が無ければ登録し、有れば更新する。 */
    public void upsert(long id, String value) {
        Optional<String> found = find(id);
        if (found.isEmpty()) {
            dsl.execute("INSERT INTO item (id, name) VALUES (?, ?)", id, value);
            return;
        }
        dsl.execute("UPDATE item SET name = ? WHERE id = ?", value, id);
    }
}

package com.example.replica.jooq;

import java.util.Optional;

import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

import com.example.replica.routing.ItemStore;

/**
 * jOOQ での「参照してから登録または更新」。
 *
 * <p>MyBatis と同じく INSERT や UPDATE をそのまま送るため、
 * readOnly を指定したトランザクションでは例外が発生する。
 */
@Component
public class JooqItemStore implements ItemStore {

    private final DSLContext dsl;

    public JooqItemStore(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public String name() {
        return "jOOQ";
    }

    @Override
    public Optional<String> find(long id) {
        String name = dsl.resultQuery("SELECT name FROM item WHERE id = ?", id).fetchOne(0, String.class);
        return Optional.ofNullable(name);
    }

    @Override
    public void upsert(long id, String value) {
        Optional<String> found = find(id);
        if (found.isEmpty()) {
            dsl.execute("INSERT INTO item (id, name) VALUES (?, ?)", id, value);
            return;
        }
        dsl.execute("UPDATE item SET name = ? WHERE id = ?", value, id);
    }
}

package com.example.replica.mybatis;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.example.replica.routing.ItemStore;

/**
 * MyBatis での「参照してから登録または更新」。
 *
 * <p>readOnly を指定したトランザクションでは、参照も更新もレプリカに向かう。
 * INSERT や UPDATE をそのまま送るため、レプリカが読み取り専用であることを理由に拒否され、
 * 例外が発生する。JPA のように黙って消えることはない。
 */
@Component
public class MyBatisItemStore implements ItemStore {

    private final ItemMapper mapper;

    public MyBatisItemStore(ItemMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String name() {
        return "MyBatis";
    }

    @Override
    public Optional<String> find(long id) {
        return Optional.ofNullable(mapper.findName(id));
    }

    @Override
    public void upsert(long id, String value) {
        String found = mapper.findName(id);
        if (found == null) {
            mapper.insert(id, value);
            return;
        }
        mapper.update(id, value);
    }
}

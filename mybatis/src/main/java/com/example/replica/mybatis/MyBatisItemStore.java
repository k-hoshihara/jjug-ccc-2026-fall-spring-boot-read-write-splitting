package com.example.replica.mybatis;

import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * MyBatis での「参照してから登録または更新」。
 *
 * <p>INSERT 文や UPDATE 文をそのまま送信するため、readOnly のトランザクションでは
 * 送信した時点で拒否され、例外が発生する。
 */
@Component
public class MyBatisItemStore {

    private final ItemMapper mapper;

    public MyBatisItemStore(ItemMapper mapper) {
        this.mapper = mapper;
    }

    /** id に対応する名前を返す。無ければ空。 */
    public Optional<String> find(long id) {
        return Optional.ofNullable(mapper.findName(id));
    }

    /** id が無ければ登録し、有れば更新する。 */
    public void upsert(long id, String value) {
        String found = mapper.findName(id);
        if (found == null) {
            mapper.insert(id, value);
            return;
        }
        mapper.update(id, value);
    }
}

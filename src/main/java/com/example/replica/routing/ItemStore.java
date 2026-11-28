package com.example.replica.routing;

import java.util.Optional;

/**
 * 参照してから登録または更新する処理。
 *
 * <p>「探して、無ければ登録、有れば更新」という、実務でよくある形を再現する。
 * このトランザクションに readOnly を指定すると参照がレプリカに向かい、
 * 続く更新が成立しなくなる。そのときの振る舞いが OR マッパーによって異なる。
 */
public interface ItemStore {

    /** 実装の名前。テストの出力に使う。 */
    String name();

    /** id に対応する名前を返す。無ければ空。 */
    Optional<String> find(long id);

    /** id が無ければ登録し、有れば更新する。 */
    void upsert(long id, String value);
}

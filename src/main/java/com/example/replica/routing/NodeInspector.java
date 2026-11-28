package com.example.replica.routing;

/**
 * いま接続しているのがプライマリかレプリカかを問い合わせる。
 *
 * <p>OR マッパーごとに実装を用意し、同じトランザクション属性で同じ結果になることを確かめる。
 */
public interface NodeInspector {

    /** 実装の名前。テストの出力に使う。 */
    String name();

    /** 現在の接続先を返す。 */
    DataSourceKey currentNode();
}

package com.example.replica.routing;

/** 振り分け先を表すキー。 */
public enum DataSourceKey {

    /** 更新用。プライマリに接続する。 */
    WRITER,

    /** 参照用。リードレプリカに接続する。 */
    READER
}

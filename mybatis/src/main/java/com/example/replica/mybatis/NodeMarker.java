package com.example.replica.mybatis;

import java.util.Locale;

import com.example.replica.routing.DataSourceKey;

/**
 * 接続先の判定に使う問い合わせ結果を {@link DataSourceKey} に変換する。
 *
 * <p>MySQL は {@code SELECT @@read_only} が 1 を、
 * PostgreSQL は {@code SELECT pg_is_in_recovery()} が true を返したときにレプリカである。
 */
final class NodeMarker {

    private NodeMarker() {}

    static DataSourceKey of(Object marker) {
        if (marker == null) {
            return DataSourceKey.WRITER;
        }
        String value = String.valueOf(marker).trim().toLowerCase(Locale.ROOT);
        if (value.equals("1") || value.equals("true") || value.equals("t")) {
            return DataSourceKey.READER;
        }
        return DataSourceKey.WRITER;
    }
}

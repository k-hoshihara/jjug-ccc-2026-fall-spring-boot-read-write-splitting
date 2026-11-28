package com.example.replica.mybatis;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 接続先を判定する問い合わせ。
 *
 * <p>MyBatis はアノテーションに SQL を静的に書くため、データベースごとにメソッドを分ける。
 * 実行時に SQL を組み立てる JPA や jOOQ との違いが出る箇所である。
 */
@Mapper
public interface NodeMapper {

    /** MySQL 用。レプリカでは 1 が返る。 */
    @Select("SELECT @@read_only")
    Object mysqlReadOnly();

    /** PostgreSQL 用。レプリカでは true が返る。 */
    @Select("SELECT pg_is_in_recovery()")
    Object postgresInRecovery();
}

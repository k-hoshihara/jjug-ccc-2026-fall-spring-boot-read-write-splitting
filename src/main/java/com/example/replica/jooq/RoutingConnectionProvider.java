package com.example.replica.jooq;

import java.sql.Connection;

import javax.sql.DataSource;

import org.jooq.ConnectionProvider;
import org.jooq.exception.DataAccessException;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.replica.routing.DataSourceKey;

/**
 * jOOQ 固有の差し込み先を使って振り分けを行う実装。
 *
 * <p>MyBatis と JPA が DataSource を差し替えるのに対し、jOOQ は接続の取得そのものを
 * {@link ConnectionProvider} で置き換えられる。AbstractRoutingDataSource と
 * LazyConnectionDataSourceProxy を使わずに、同じ判定をここで行える。
 *
 * <p>ただしトランザクション管理は Spring の PlatformTransactionManager が持つため、
 * 実運用でこちらを選ぶ場合は、トランザクションがどの DataSource に束縛されるかを
 * 合わせて設計する必要がある。本クラスは差し込み先の違いを示すための実装である。
 */
public class RoutingConnectionProvider implements ConnectionProvider {

    private final DataSource writer;
    private final DataSource reader;

    public RoutingConnectionProvider(DataSource writer, DataSource reader) {
        this.writer = writer;
        this.reader = reader;
    }

    @Override
    public Connection acquire() throws DataAccessException {
        return DataSourceUtils.getConnection(target());
    }

    @Override
    public void release(Connection connection) throws DataAccessException {
        DataSourceUtils.releaseConnection(connection, target());
    }

    private DataSource target() {
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return reader;
        }
        return writer;
    }

    /** 判定結果を外から確認するために公開する。 */
    public DataSourceKey currentKey() {
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return DataSourceKey.READER;
        }
        return DataSourceKey.WRITER;
    }
}

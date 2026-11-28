package com.example.replica.routing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * 進行中のトランザクションが読み取り専用かどうかで接続先を切り替える DataSource。
 *
 * <p>{@link #determineCurrentLookupKey()} が呼ばれるのはコネクションを取得する瞬間である。
 * 一方 {@code TransactionSynchronizationManager} に readOnly が設定されるのは
 * {@code AbstractPlatformTransactionManager#prepareSynchronization} であり、
 * コネクションを取得する {@code doBegin} より後になる。
 *
 * <p>そのためこのクラスを単体で使うと、readOnly を指定したトランザクションでも
 * {@link DataSourceKey#WRITER} が選ばれる。コネクションの取得を最初のクエリまで遅延させる
 * {@code LazyConnectionDataSourceProxy} と組み合わせて初めて意図どおりに動く。
 *
 * <p>振り分けは効いていなくても例外が出ない。どちらを選んだかをログとメトリクスに残し、
 * 外から観測できるようにしている。
 *
 * @see org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy
 */
public class RoutingDataSource extends AbstractRoutingDataSource {

    /** メトリクスの名前。node タグに writer / reader が入る。 */
    public static final String METRIC_NAME = "datasource.routing";

    private static final Logger log = LoggerFactory.getLogger(RoutingDataSource.class);

    private final Counter writerCounter;
    private final Counter readerCounter;

    public RoutingDataSource(MeterRegistry registry) {
        this.writerCounter = counter(registry, DataSourceKey.WRITER);
        this.readerCounter = counter(registry, DataSourceKey.READER);
    }

    @Override
    protected Object determineCurrentLookupKey() {
        DataSourceKey key = decide();
        count(key);
        if (log.isDebugEnabled()) {
            log.debug("接続先を {} に決めた", key);
        }
        return key;
    }

    private DataSourceKey decide() {
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return DataSourceKey.READER;
        }
        return DataSourceKey.WRITER;
    }

    private void count(DataSourceKey key) {
        if (key == DataSourceKey.READER) {
            readerCounter.increment();
            return;
        }
        writerCounter.increment();
    }

    private static Counter counter(MeterRegistry registry, DataSourceKey key) {
        return Counter.builder(METRIC_NAME)
                .description("振り分けた接続先の回数")
                .tag("node", key.name().toLowerCase())
                .register(registry);
    }
}

package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.jpa.JpaItemStore;
import com.example.replica.jpa.JpaNodeInspector;
import com.example.replica.routing.DataSourceKey;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * LazyConnectionDataSourceProxy を使わない構成の検証。
 *
 * <p>readOnly を指定しても Reader に接続されないこと、そのとき例外は出ないこと、
 * Reader のコネクションプールが一度も使われないことを固定する。
 *
 * <p>サブクラスで {@code app.datasource.lazy=false} とデータベースのプロファイルを与える。
 */
abstract class AbstractWithoutLazyProxyIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() * 1000 + 500_000);

    @Autowired
    private JpaNodeInspector inspector;

    @Autowired
    private JpaItemStore store;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    @DisplayName("異常系 #1: readOnly を指定しても Writer に接続され、例外は出ない")
    void readOnlyTransactionGoesToWriter() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);

        // act
        DataSourceKey key = readOnly.execute(status -> inspector.currentNode());

        // assert
        assertThat(key).isEqualTo(DataSourceKey.WRITER);
    }

    @Test
    @DisplayName("正常系 #1: readOnly を指定しないトランザクションは Writer に接続される")
    void readWriteTransactionGoesToWriter() {
        // arrange
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);

        // act
        DataSourceKey key = readWrite.execute(status -> inspector.currentNode());

        // assert
        assertThat(key).isEqualTo(DataSourceKey.WRITER);
    }

    @Test
    @DisplayName("異常系 #2: readOnly のトランザクションを実行しても Reader のプールからは取得されない")
    void readerPoolIsNeverUsed() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        long readerBefore = acquired("reader");
        long writerBefore = acquired("writer");

        // act
        readOnly.execute(status -> inspector.currentNode());

        // assert
        assertThat(acquired("reader")).isEqualTo(readerBefore);
        assertThat(acquired("writer")).isGreaterThan(writerBefore);
    }

    @Test
    @DisplayName("異常系 #3: readOnly のトランザクションで書き込むと、Writer に接続していても例外が出ないまま反映されない")
    void writeInReadOnlyTransactionIsNotAppliedEvenOnWriter() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);
        long id = SEQ.incrementAndGet();

        // act
        Throwable thrown = catchThrowable(() -> readOnly.executeWithoutResult(status -> store.upsert(id, "created")));

        // assert
        assertThat(thrown).as("JPA は例外を投げない").isNull();
        Optional<String> found = readWrite.execute(status -> store.find(id));
        assertThat(found).isEmpty();

        System.out.printf("[lazy=false] %s%n", Failures.describe(thrown));
    }

    private long acquired(String pool) {
        Timer timer = meterRegistry
                .find("hikaricp.connections.acquire")
                .tag("pool", pool)
                .timer();
        if (timer == null) {
            return 0;
        }
        return timer.count();
    }
}

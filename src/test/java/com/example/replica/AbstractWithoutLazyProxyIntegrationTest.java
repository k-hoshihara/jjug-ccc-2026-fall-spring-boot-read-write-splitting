package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.ItemStore;
import com.example.replica.routing.NodeInspector;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

/**
 * LazyConnectionDataSourceProxy を使わない構成の検証。
 *
 * <p>readOnly を指定しても Reader に振り分けられないこと、そのとき例外は出ないこと、
 * Reader のコネクションプールが一度も使われないことを固定する。
 * セッションで「この2つを設定するだけでは機能しない」と述べている状態そのものである。
 *
 * <p>サブクラスで {@code app.datasource.lazy=false} とデータベースのプロファイルを与える。
 */
abstract class AbstractWithoutLazyProxyIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() * 1000 + 500_000);

    @Autowired
    private List<NodeInspector> inspectors;

    @Autowired
    private List<ItemStore> stores;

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

        // act & assert
        assertThat(inspectors).isNotEmpty();
        for (NodeInspector inspector : inspectors) {
            DataSourceKey key = readOnly.execute(status -> inspector.currentNode());
            assertThat(key).as(inspector.name()).isEqualTo(DataSourceKey.WRITER);
        }
    }

    @Test
    @DisplayName("正常系 #1: readOnly を指定しないトランザクションは Writer に接続される")
    void readWriteTransactionGoesToWriter() {
        // arrange
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);

        // act & assert
        for (NodeInspector inspector : inspectors) {
            DataSourceKey key = readWrite.execute(status -> inspector.currentNode());
            assertThat(key).as(inspector.name()).isEqualTo(DataSourceKey.WRITER);
        }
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
        for (NodeInspector inspector : inspectors) {
            readOnly.execute(status -> inspector.currentNode());
        }

        // assert
        assertThat(acquired("reader")).isEqualTo(readerBefore);
        assertThat(acquired("writer")).isGreaterThan(writerBefore);
    }

    @Test
    @DisplayName("異常系 #3: readOnly のトランザクションで書き込むと、Writer に接続していても成立しない")
    void writeInReadOnlyTransactionFailsEvenOnWriter() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);

        for (ItemStore store : stores) {
            long id = SEQ.incrementAndGet();

            // act
            Throwable thrown =
                    catchThrowable(() -> readOnly.executeWithoutResult(status -> store.upsert(id, "created")));

            // assert
            if (store.name().equals("JPA")) {
                assertThat(thrown).as("JPA は例外を投げない").isNull();
            } else {
                assertThat(thrown).as(store.name() + " は例外を投げる").isNotNull();
            }

            Optional<String> found = readWrite.execute(status -> store.find(id));
            assertThat(found).as(store.name() + " の書き込みは成立しない").isEmpty();

            System.out.printf("[lazy=false][%s] %s%n", store.name(), describe(thrown));
        }
    }

    private long acquired(String pool) {
        Timer timer = meterRegistry.find("hikaricp.connections.acquire").tag("pool", pool).timer();
        if (timer == null) {
            return 0;
        }
        return timer.count();
    }

    private String describe(Throwable thrown) {
        if (thrown == null) {
            return "例外は発生しない";
        }
        Throwable current = thrown;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return thrown.getClass().getSimpleName() + " / " + String.valueOf(current.getMessage()).replace('\n', ' ');
    }
}

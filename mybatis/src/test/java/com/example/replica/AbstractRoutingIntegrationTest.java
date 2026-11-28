package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.mybatis.MyBatisItemStore;
import com.example.replica.mybatis.MyBatisNodeInspector;
import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.RoutingDataSource;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * LazyConnectionDataSourceProxy を使う構成で、振り分けが機能することを確かめる。
 *
 * <p>データベースごとの差はサブクラスのプロファイルで与える。
 */
abstract class AbstractRoutingIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() * 1000);

    @Autowired
    private MyBatisNodeInspector inspector;

    @Autowired
    private MyBatisItemStore store;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    @DisplayName("正常系 #1: readOnly を指定したトランザクションは Reader に接続する")
    void routesToReaderInReadOnlyTransaction() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);

        // act
        DataSourceKey key = readOnly.execute(status -> inspector.currentNode());

        // assert
        assertThat(key).isEqualTo(DataSourceKey.READER);
    }

    @Test
    @DisplayName("正常系 #2: readOnly を指定しないトランザクションは Writer に接続する")
    void routesToWriterInReadWriteTransaction() {
        // arrange
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);

        // act
        DataSourceKey key = readWrite.execute(status -> inspector.currentNode());

        // assert
        assertThat(key).isEqualTo(DataSourceKey.WRITER);
    }

    @Test
    @DisplayName("正常系 #3: readOnly を指定しなければ、参照してから登録と更新ができる")
    void upsertSucceedsInReadWriteTransaction() {
        // arrange
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);
        long id = SEQ.incrementAndGet();

        // act
        readWrite.executeWithoutResult(status -> store.upsert(id, "created"));
        readWrite.executeWithoutResult(status -> store.upsert(id, "updated"));

        // assert
        Optional<String> found = readWrite.execute(status -> store.find(id));
        assertThat(found).contains("updated");
    }

    @Test
    @DisplayName("異常系 #1: readOnly のトランザクションで書き込むと例外になり、書き込みは反映されない")
    void writeInReadOnlyTransactionIsNotApplied() {
        // arrange
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);
        long id = SEQ.incrementAndGet();

        // act
        Throwable thrown = catchThrowable(() -> readOnly.executeWithoutResult(status -> store.upsert(id, "created")));

        // assert
        assertThat(thrown).isNotNull();
        Optional<String> found = readWrite.execute(status -> store.find(id));
        assertThat(found).isEmpty();

        System.out.printf("[lazy=true] %s%n", Failures.describe(thrown));
    }

    @Test
    @DisplayName("正常系 #4: 振り分けた接続先がメトリクスに記録される")
    void countsRoutedNode() {
        // arrange
        double before = routed("reader");
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);

        // act
        readOnly.execute(status -> inspector.currentNode());

        // assert
        assertThat(routed("reader")).isGreaterThan(before);
    }

    @Test
    @DisplayName("正常系 #5: トランザクションマネージャは DataSourceTransactionManager である")
    void usesExpectedTransactionManager() {
        assertThat(transactionManager).isInstanceOf(DataSourceTransactionManager.class);
        System.out.printf("[transactionManager] %s%n", transactionManager.getClass().getName());
    }

    private double routed(String node) {
        return meterRegistry
                .get(RoutingDataSource.METRIC_NAME)
                .tag("node", node)
                .counter()
                .count();
    }
}

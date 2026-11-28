package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.routing.NodeInspector;
import com.example.replica.routing.RoutingDataSource;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * 振り分けの成否をメトリクスから観測できることを確かめる。
 *
 * <p>Datadog や Prometheus には、この {@code datasource.routing} を node タグ付きで送る。
 * reader の比率が下がったときに、振り分けが効かなくなったことに気付ける。
 */
@SpringBootTest
@ActiveProfiles("postgres")
class RoutingMetricsIntegrationTest {

    @Autowired
    private List<NodeInspector> inspectors;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("正常系 #1: 振り分けた接続先がメトリクスに記録される")
    void countsRoutedNode() {
        // arrange
        double before = count("reader");
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);

        // act
        readOnly.execute(status -> inspectors.getFirst().currentNode());

        // assert
        assertThat(count("reader")).isGreaterThan(before);
    }

    private double count(String node) {
        return meterRegistry.get(RoutingDataSource.METRIC_NAME).tag("node", node).counter().count();
    }
}

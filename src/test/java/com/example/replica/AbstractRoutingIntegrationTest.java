package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.routing.DataSourceKey;
import com.example.replica.routing.NodeInspector;

/**
 * 振り分けが効いていることを、OR マッパーごとに確かめる。
 *
 * <p>データベースごとの差はプロファイルで与える。
 */
abstract class AbstractRoutingIntegrationTest {

    @Autowired
    private List<NodeInspector> inspectors;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("正常系 #1: readOnly を指定したトランザクションでは Reader に接続する")
    void routesToReaderInReadOnlyTransaction() {
        // arrange
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);

        // act & assert
        assertThat(inspectors).isNotEmpty();
        for (NodeInspector inspector : inspectors) {
            DataSourceKey key = template.execute(status -> inspector.currentNode());
            assertThat(key).as(inspector.name()).isEqualTo(DataSourceKey.READER);
        }
    }

    @Test
    @DisplayName("正常系 #2: readOnly を指定しないトランザクションでは Writer に接続する")
    void routesToWriterInReadWriteTransaction() {
        // arrange
        TransactionTemplate template = new TransactionTemplate(transactionManager);

        // act & assert
        for (NodeInspector inspector : inspectors) {
            DataSourceKey key = template.execute(status -> inspector.currentNode());
            assertThat(key).as(inspector.name()).isEqualTo(DataSourceKey.WRITER);
        }
    }
}

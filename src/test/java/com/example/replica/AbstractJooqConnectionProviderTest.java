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
 * jOOQ 固有の差し込み先を使ったときの振る舞いを確かめる。
 *
 * <p>LazyConnectionDataSourceProxy を使わない構成で動かす。
 * jOOQ はクエリを実行する時点で ConnectionProvider から接続を取るため振り分けが効くが、
 * DataSource を差し替えている MyBatis と JPA は効かない。
 * 差し込み先の違いが、同じ構成で並べて確認できる。
 */
abstract class AbstractJooqConnectionProviderTest {

    @Autowired
    private List<NodeInspector> inspectors;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("正常系 #1: 遅延させない構成でも jOOQ は ConnectionProvider により Reader に接続する")
    void jooqRoutesToReaderWithoutLazyProxy() {
        // arrange
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);
        NodeInspector jooq = inspectorNamed("jOOQ");

        // act
        DataSourceKey key = template.execute(status -> jooq.currentNode());

        // assert
        assertThat(key).isEqualTo(DataSourceKey.READER);
    }

    @Test
    @DisplayName("正常系 #2: 同じ構成でも MyBatis と JPA は Writer に接続する")
    void othersStayOnWriterWithoutLazyProxy() {
        // arrange
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);

        // act & assert
        for (String name : List.of("MyBatis", "JPA")) {
            NodeInspector inspector = inspectorNamed(name);
            DataSourceKey key = template.execute(status -> inspector.currentNode());
            assertThat(key).as(name).isEqualTo(DataSourceKey.WRITER);
        }
    }

    private NodeInspector inspectorNamed(String name) {
        return inspectors.stream()
                .filter(inspector -> inspector.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " の実装が見つからない"));
    }
}

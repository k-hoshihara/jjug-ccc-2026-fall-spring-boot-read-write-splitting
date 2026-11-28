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

import com.example.replica.routing.ItemStore;

/**
 * 「参照してから登録または更新」がトランザクション属性でどう変わるかを確かめる。
 *
 * <p>readOnly を指定しなければ参照も更新も Writer に向かい、そのまま成立する。
 * readOnly を指定すると参照がレプリカに向かい、続く更新が成立しない。
 * そのときの現れ方が OR マッパーによって異なる。
 */
abstract class AbstractUpsertIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() * 1000);

    @Autowired
    private List<ItemStore> stores;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("正常系 #1: readOnly を指定しなければ、参照してから登録できる")
    void upsertSucceedsInReadWriteTransaction() {
        // arrange
        TransactionTemplate readWrite = new TransactionTemplate(transactionManager);

        for (ItemStore store : stores) {
            long id = SEQ.incrementAndGet();

            // act
            readWrite.executeWithoutResult(status -> store.upsert(id, "created"));
            readWrite.executeWithoutResult(status -> store.upsert(id, "updated"));

            // assert
            Optional<String> found = readWrite.execute(status -> store.find(id));
            assertThat(found).as(store.name()).contains("updated");
        }
    }

    @Test
    @DisplayName("異常系 #1: readOnly を指定すると、MyBatis と jOOQ は例外になり JPA は例外なく書き込みが消える")
    void upsertFailsInReadOnlyTransaction() {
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

            System.out.printf("[%s] %s%n", store.name(), describe(thrown));
        }
    }

    private String describe(Throwable thrown) {
        if (thrown == null) {
            return "例外は発生しない";
        }
        return thrown.getClass().getSimpleName() + " / " + rootMessage(thrown);
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        if (message == null) {
            return current.getClass().getName();
        }
        return message.replace('\n', ' ');
    }
}

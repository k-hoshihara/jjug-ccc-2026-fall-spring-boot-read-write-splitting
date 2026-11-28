package com.example.replica.api;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.replica.routing.ItemStore;
import com.example.replica.routing.NodeInspector;

/**
 * 振り分けの様子を確かめるための処理。
 *
 * <p>OR マッパーごとに独立したトランザクションで実行する。
 * ひとつが失敗しても他に影響しないようにするため、宣言的トランザクションではなく
 * {@link TransactionTemplate} を使う。
 */
@Service
public class RoutingService {

    private final List<NodeInspector> inspectors;
    private final List<ItemStore> stores;
    private final TransactionTemplate readOnly;
    private final TransactionTemplate readWrite;

    public RoutingService(
            List<NodeInspector> inspectors, List<ItemStore> stores, PlatformTransactionManager transactionManager) {

        this.inspectors = inspectors;
        this.stores = stores;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.readWrite = new TransactionTemplate(transactionManager);
    }

    /** readOnly を指定したトランザクションでの接続先。 */
    public List<NodeResponse> nodesInReadOnlyTransaction() {
        return nodes(readOnly);
    }

    /** readOnly を指定しないトランザクションでの接続先。 */
    public List<NodeResponse> nodesInReadWriteTransaction() {
        return nodes(readWrite);
    }

    /** readOnly を指定しないトランザクションで、参照してから登録または更新する。 */
    public List<UpsertResponse> upsert(long id, String name) {
        return upsert(readWrite, id, name);
    }

    /** readOnly を指定したトランザクションで、参照してから登録または更新する。 */
    public List<UpsertResponse> upsertInReadOnlyTransaction(long id, String name) {
        return upsert(readOnly, id, name);
    }

    private List<NodeResponse> nodes(TransactionTemplate template) {
        List<NodeResponse> responses = new ArrayList<>();
        for (NodeInspector inspector : inspectors) {
            responses.add(new NodeResponse(inspector.name(), template.execute(status -> inspector.currentNode())
                    .name()));
        }
        return responses;
    }

    private List<UpsertResponse> upsert(TransactionTemplate template, long id, String name) {
        List<UpsertResponse> responses = new ArrayList<>();
        for (ItemStore store : stores) {
            responses.add(new UpsertResponse(store.name(), attempt(template, store, id, name), storedName(store, id)));
        }
        return responses;
    }

    private String attempt(TransactionTemplate template, ItemStore store, long id, String name) {
        try {
            template.executeWithoutResult(status -> store.upsert(id, name));
            return "例外は発生しない";
        } catch (RuntimeException e) {
            return e.getClass().getSimpleName();
        }
    }

    private String storedName(ItemStore store, long id) {
        return readWrite.execute(status -> store.find(id)).orElse(null);
    }
}

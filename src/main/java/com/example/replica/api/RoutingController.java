package com.example.replica.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 振り分けの様子を HTTP から確かめる API。 */
@RestController
public class RoutingController {

    private final RoutingService service;

    public RoutingController(RoutingService service) {
        this.service = service;
    }

    /** readOnly を指定したトランザクションでの接続先を返す。 */
    @GetMapping("/api/nodes/read-only")
    public List<NodeResponse> nodesInReadOnlyTransaction() {
        return service.nodesInReadOnlyTransaction();
    }

    /** readOnly を指定しないトランザクションでの接続先を返す。 */
    @GetMapping("/api/nodes/read-write")
    public List<NodeResponse> nodesInReadWriteTransaction() {
        return service.nodesInReadWriteTransaction();
    }

    /** 参照してから登録または更新する。readOnly は指定しない。 */
    @PostMapping("/api/items/{id}")
    public List<UpsertResponse> upsert(@PathVariable long id, @RequestParam String name) {
        return service.upsert(id, name);
    }

    /** 参照してから登録または更新する。readOnly を指定するため成立しない。 */
    @PostMapping("/api/items/{id}/read-only")
    public List<UpsertResponse> upsertInReadOnlyTransaction(@PathVariable long id, @RequestParam String name) {
        return service.upsertInReadOnlyTransaction(id, name);
    }
}

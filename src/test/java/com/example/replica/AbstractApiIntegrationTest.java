package com.example.replica;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

import com.example.replica.api.NodeResponse;
import com.example.replica.api.UpsertResponse;

/** API 経由で振り分けを確かめる。 */
abstract class AbstractApiIntegrationTest {

    @LocalServerPort
    private int port;

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    @Test
    @DisplayName("正常系 #1: readOnly を指定した API では、すべての OR マッパーが Reader を返す")
    void readOnlyEndpointReturnsReader() {
        // act
        List<NodeResponse> nodes = get("/api/nodes/read-only");

        // assert
        assertThat(nodes).hasSize(3);
        assertThat(nodes).allSatisfy(node -> assertThat(node.node()).as(node.mapper()).isEqualTo("READER"));
    }

    @Test
    @DisplayName("正常系 #2: readOnly を指定しない API では、すべての OR マッパーが Writer を返す")
    void readWriteEndpointReturnsWriter() {
        // act
        List<NodeResponse> nodes = get("/api/nodes/read-write");

        // assert
        assertThat(nodes).hasSize(3);
        assertThat(nodes).allSatisfy(node -> assertThat(node.node()).as(node.mapper()).isEqualTo("WRITER"));
    }

    @Test
    @DisplayName("正常系 #3: readOnly を指定しない API では、参照してから登録できる")
    void upsertEndpointStoresValue() {
        // arrange
        long id = System.nanoTime();

        // act
        List<UpsertResponse> responses = post("/api/items/" + id + "?name=created");

        // assert
        assertThat(responses).hasSize(3);
        assertThat(responses).allSatisfy(response -> {
            assertThat(response.outcome()).as(response.mapper()).isEqualTo("例外は発生しない");
            assertThat(response.storedName()).as(response.mapper()).isEqualTo("created");
        });
    }

    @Test
    @DisplayName("異常系 #1: readOnly を指定した API では書き込みが成立せず、JPA だけ例外にならない")
    void readOnlyUpsertEndpointDoesNotStoreValue() {
        // arrange
        long id = System.nanoTime();

        // act
        List<UpsertResponse> responses = post("/api/items/" + id + "/read-only?name=created");

        // assert
        assertThat(responses).hasSize(3);
        for (UpsertResponse response : responses) {
            assertThat(response.storedName()).as(response.mapper() + " は書き込めない").isNull();
            if (response.mapper().equals("JPA")) {
                assertThat(response.outcome()).isEqualTo("例外は発生しない");
            } else {
                assertThat(response.outcome()).as(response.mapper()).isNotEqualTo("例外は発生しない");
            }
        }
    }

    private List<NodeResponse> get(String path) {
        return client().get().uri(path).retrieve().body(new ParameterizedTypeReference<>() {});
    }

    private List<UpsertResponse> post(String path) {
        return client().post().uri(path).retrieve().body(new ParameterizedTypeReference<>() {});
    }
}

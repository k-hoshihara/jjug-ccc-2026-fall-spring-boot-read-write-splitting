package com.example.replica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Reader/Writer 振り分けの実装サンプル。
 *
 * <p>Spring Modulith のモジュールとして、共通部品の routing と、
 * OR マッパーごとの実装である mybatis / jpa / jooq を分けている。
 */
@SpringBootApplication
public class ReplicaRoutingApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReplicaRoutingApplication.class, args);
    }
}

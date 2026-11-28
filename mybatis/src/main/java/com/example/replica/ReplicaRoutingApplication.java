package com.example.replica;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * MyBatis でのリードレプリカ振り分けのサンプル。
 *
 * <p>{@code routing} パッケージが、自分のアプリケーションに組み込む部品である。
 * {@code mybatis} パッケージは、振り分けを検証するためのコードである。
 */
@SpringBootApplication
public class ReplicaRoutingApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReplicaRoutingApplication.class, args);
    }
}

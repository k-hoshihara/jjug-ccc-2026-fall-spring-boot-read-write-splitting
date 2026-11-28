package com.example.replica.routing;

import java.util.HashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import com.zaxxer.hikari.HikariDataSource;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * 振り分け用の DataSource を組み立てる。
 *
 * <p>{@link RoutingDataSource} を {@link LazyConnectionDataSourceProxy} の委譲先に指定し、
 * 物理コネクションの取得を最初のクエリまで遅延させる。
 * 遅延させることで、接続先を決める時点では readOnly の指定が判定に伝わっている。
 */
@Configuration
@EnableConfigurationProperties(ReplicationProperties.class)
public class RoutingDataSourceConfig {

    @Bean
    public DataSource writerDataSource(ReplicationProperties properties) {
        return build(properties.writer(), "writer");
    }

    @Bean
    public DataSource readerDataSource(ReplicationProperties properties) {
        return build(properties.reader(), "reader");
    }

    @Bean
    @Primary
    public DataSource dataSource(
            DataSource writerDataSource,
            DataSource readerDataSource,
            ReplicationProperties properties,
            MeterRegistry meterRegistry) {

        Map<Object, Object> targets = new HashMap<>();
        targets.put(DataSourceKey.WRITER, writerDataSource);
        targets.put(DataSourceKey.READER, readerDataSource);

        RoutingDataSource routing = new RoutingDataSource(meterRegistry);
        routing.setTargetDataSources(targets);
        routing.setDefaultTargetDataSource(writerDataSource);
        routing.afterPropertiesSet();

        if (!properties.lazy()) {
            // 遅延させない構成。readOnly の指定が判定に間に合わず、参照も Writer に接続される
            return routing;
        }
        return new LazyConnectionDataSourceProxy(routing);
    }

    private DataSource build(ReplicationProperties.Node node, String poolName) {
        HikariDataSource dataSource = DataSourceBuilder.create()
                .type(HikariDataSource.class)
                .url(node.url())
                .username(node.username())
                .password(node.password())
                .build();
        dataSource.setPoolName(poolName);
        dataSource.setMaximumPoolSize(5);
        return dataSource;
    }
}

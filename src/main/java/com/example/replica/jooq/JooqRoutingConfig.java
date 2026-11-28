package com.example.replica.jooq;

import java.util.Locale;

import javax.sql.DataSource;

import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.impl.DefaultConfiguration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * jOOQ 固有の差し込み先を使う構成。
 *
 * <p>{@code app.jooq.connection-provider=routing} を指定したときだけ有効になる。
 * DSLContext を自前で組み立てるため、Spring Boot の自動設定は働かない。
 *
 * <p>この構成では AbstractRoutingDataSource も LazyConnectionDataSourceProxy も使わない。
 * jOOQ はクエリを実行する時点で {@link org.jooq.ConnectionProvider#acquire()} を呼ぶため、
 * その時点では readOnly の指定がすでに判定に伝わっている。
 * コネクションの取得タイミングの問題を、jOOQ の側で回避できる。
 */
@Configuration
@ConditionalOnProperty(name = "app.jooq.connection-provider", havingValue = "routing")
public class JooqRoutingConfig {

    @Bean
    public RoutingConnectionProvider routingConnectionProvider(
            @Qualifier("writerDataSource") DataSource writerDataSource,
            @Qualifier("readerDataSource") DataSource readerDataSource) {
        return new RoutingConnectionProvider(writerDataSource, readerDataSource);
    }

    @Bean
    public DSLContext dslContext(
            RoutingConnectionProvider routingConnectionProvider,
            @Value("${spring.jooq.sql-dialect}") String dialectName) {

        DefaultConfiguration configuration = new DefaultConfiguration();
        configuration.set(routingConnectionProvider);
        configuration.set(SQLDialect.valueOf(dialectName.toUpperCase(Locale.ROOT)));
        return DSL.using(configuration);
    }
}

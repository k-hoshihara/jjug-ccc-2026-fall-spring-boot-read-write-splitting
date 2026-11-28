package com.example.replica;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** PostgreSQL に対する jOOQ ConnectionProvider の検証。 */
@SpringBootTest(properties = {"app.datasource.lazy=false", "app.jooq.connection-provider=routing"})
@ActiveProfiles("postgres")
class PostgresJooqConnectionProviderTest extends AbstractJooqConnectionProviderTest {}

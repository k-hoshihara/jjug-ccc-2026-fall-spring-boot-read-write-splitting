package com.example.replica;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** PostgreSQL に対する、LazyConnectionDataSourceProxy を使わない構成の検証。compose.yml を起動しておくこと。 */
@SpringBootTest(properties = "app.datasource.lazy=false")
@ActiveProfiles("postgres")
class PostgresWithoutLazyProxyIntegrationTest extends AbstractWithoutLazyProxyIntegrationTest {}

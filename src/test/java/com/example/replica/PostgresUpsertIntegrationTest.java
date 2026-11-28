package com.example.replica;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** PostgreSQL に対する登録と更新の検証。 */
@SpringBootTest
@ActiveProfiles("postgres")
class PostgresUpsertIntegrationTest extends AbstractUpsertIntegrationTest {}

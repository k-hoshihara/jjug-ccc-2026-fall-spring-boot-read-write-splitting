package com.example.replica;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** MySQL に対する登録と更新の検証。 */
@SpringBootTest
@ActiveProfiles("mysql")
class MySqlUpsertIntegrationTest extends AbstractUpsertIntegrationTest {}

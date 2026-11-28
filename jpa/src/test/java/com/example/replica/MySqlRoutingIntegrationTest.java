package com.example.replica;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** MySQL に対する振り分けの検証。compose.yml を起動しておくこと。 */
@SpringBootTest
@ActiveProfiles("mysql")
class MySqlRoutingIntegrationTest extends AbstractRoutingIntegrationTest {}

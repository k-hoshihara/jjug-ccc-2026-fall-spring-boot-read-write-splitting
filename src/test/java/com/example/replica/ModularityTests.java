package com.example.replica;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Spring Modulith によるモジュール構成の検証。 */
class ModularityTests {

    private static final ApplicationModules MODULES = ApplicationModules.of(ReplicaRoutingApplication.class);

    @Test
    @DisplayName("正常系 #1: モジュール間の依存が規約に反していない")
    void verifiesModuleStructure() {
        // act & assert
        MODULES.verify();
    }

    @Test
    @DisplayName("正常系 #2: モジュール構成を出力する")
    void printsModules() {
        // act & assert
        MODULES.forEach(module -> System.out.println(module.getDisplayName()));
    }
}

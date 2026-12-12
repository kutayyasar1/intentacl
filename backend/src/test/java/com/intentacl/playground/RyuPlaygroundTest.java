package com.intentacl.playground;

import com.intentacl.adapter.RyuProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Deneme dosyasındaki kuralları gerçek Ryu'ya uygular ve <b>ağda bırakır</b>:
 * {@code .\mvnw.cmd -pl backend -am test -Dtest=RyuPlaygroundTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"}
 *
 * <p>Adres verilmezse atlanır, bu yüzden {@code verify} sanal makine olmadan da çalışır.
 * Deneme dosyasında hata olsa bile test başarısız olmaz; hata konsola yazılır.
 */
class RyuPlaygroundTest {

    @Test
    @EnabledIfSystemProperty(named = "intentacl.ryu.base-url", matches = ".+")
    void runPlaygroundFile() {
        RyuProperties properties = RyuProperties.DEFAULTS
                .withBaseUrl(System.getProperty("intentacl.ryu.base-url"));
        String report = RyuPlayground.run(RyuPlayground.findDefault(), properties);
        System.out.println(report);
        assertFalse(report.isEmpty());
    }
}

package com.intentacl.playground;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Deneme dosyasını çalıştırıp sonucu konsola yazdırır:
 * {@code .\mvnw.cmd test -Dtest=ConflictPlaygroundTest}
 *
 * <p>Deneme dosyasında hata olsa bile test başarısız olmaz; hata mesajı konsola yazılır.
 */
class ConflictPlaygroundTest {

    @Test
    void runPlaygroundFile() {
        String report = ConflictPlayground.run(ConflictPlayground.findDefault());
        System.out.println(report);
        assertFalse(report.isEmpty());
    }
}

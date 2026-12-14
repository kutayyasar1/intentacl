package com.intentacl.playground;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Niyet cümlelerini gerçek LLM'e çevirtip zincirin tamamını konsola yazdırır:
 * {@code .\mvnw.cmd -pl backend -am test -Dtest=CeviriPlaygroundTest "-Dintentacl.deney.adres=http://localhost:11434"}
 *
 * <p>Tek bir cümle için {@code "-Dintentacl.niyet=..."} ekleyin; o zaman deneme dosyasındaki liste
 * yok sayılır.
 *
 * <p>Adres verilmezse atlanır, bu yüzden {@code verify} Ollama olmadan da çalışır ve her derlemede
 * modeli boşuna çalıştırmaz. Deneme dosyasında ya da çeviride hata olsa bile test başarısız olmaz;
 * hata konsola yazılır — bu araç ölçüm değil, gözle görme aracıdır. Ölçüm için
 * {@code TranslationExperimentTest} kullanılır.
 */
class CeviriPlaygroundTest {

    @Test
    @EnabledIfSystemProperty(named = CeviriPlayground.ADDRESS_PROPERTY, matches = ".+")
    void runPlaygroundFile() {
        String report = CeviriPlayground.run(CeviriPlayground.findDefault());
        System.out.println(report);
        System.out.println("Raporun UTF-8 kopyası: " + CeviriPlayground.save(report));
        assertFalse(report.isEmpty());
    }
}

package com.intentacl.playground;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Niyet cümlelerini gerçek LLM'e çevirtip zincirin tamamını konsola yazdırır:
 * {@code .\mvnw.cmd -pl backend -am test -Dtest=CeviriPlaygroundTest "-Dintentacl.deney.adres=http://localhost:11434"}
 *
 * <p>Tek bir cümle için {@code "-Dintentacl.niyet=..."} ekleyin; o zaman deneme dosyasındaki liste
 * yok sayılır. Kuralları <b>gerçek ağa yazdırmak</b> için
 * {@code "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"} ekleyin.
 *
 * <p>İki adresten hiçbiri verilmezse atlanır, bu yüzden {@code verify} ne Ollama ne sanal makine
 * ister ve her derlemede modeli boşuna çalıştırmaz. Deneme dosyasında ya da çeviride hata olsa bile
 * test başarısız olmaz; hata konsola yazılır — bu araç ölçüm değil, gözle görme aracıdır. Ölçüm
 * için {@code TranslationExperimentTest} kullanılır.
 */
class CeviriPlaygroundTest {

    /**
     * Ollama adresi verilmişse, ya da yalnızca Ryu adresi verilmişse (o zaman LLM için öntanımlı
     * {@code http://localhost:11434} kullanılır) araç çalışır.
     */
    static boolean addressGiven() {
        return given(CeviriPlayground.ADDRESS_PROPERTY) || given(CeviriPlayground.RYU_PROPERTY);
    }

    private static boolean given(String property) {
        String value = System.getProperty(property);
        return value != null && !value.isBlank();
    }

    @Test
    @EnabledIf(value = "addressGiven", disabledReason =
            "-Dintentacl.deney.adres (Ollama) ya da -Dintentacl.ryu.base-url (Ryu) verilmedi")
    void runPlaygroundFile() {
        String report = CeviriPlayground.run(CeviriPlayground.findDefault());
        System.out.println(report);
        System.out.println("Raporun UTF-8 kopyası: " + CeviriPlayground.save(report));
        assertFalse(report.isEmpty());
    }
}

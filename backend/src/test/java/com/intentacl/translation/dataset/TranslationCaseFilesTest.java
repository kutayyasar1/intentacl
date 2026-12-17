package com.intentacl.translation.dataset;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObjectType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Çeviri test kümesinin kendi tutarlılığı. LLM gerektirmez, her derlemede çalışır: deney
 * yürütülmeden önce veri kümesinin eksiksiz olduğunu güvence altına alır.
 */
class TranslationCaseFilesTest {

    private final List<TranslationCase> cases = TranslationCaseFiles.load();

    @Test
    @DisplayName("Envanter okunur ve adlar türlerine göre çözülür")
    void inventoryLoads() {
        Inventory inventory = TranslationCaseFiles.inventory();

        assertThat(inventory.size()).isGreaterThanOrEqualTo(11);
        assertThat(inventory.resolveAddress("guest_net")).isPresent();
        assertThat(inventory.resolveAddress("web_server")).isPresent();
        assertThat(inventory.resolveService("https")).isPresent();
        assertThat(inventory.namesOf(InventoryObjectType.SUBNET)).contains("guest_net", "staff_net", "lab_net");
        assertThat(inventory.namesOf(InventoryObjectType.HOST)).contains("web_server", "db_server", "accounting");
        assertThat(inventory.namesOf(InventoryObjectType.SERVICE)).contains("https", "ssh", "dns");
        assertThat(inventory.find("olmayan_ad")).isEmpty();
    }

    @Test
    @DisplayName("Yüz vakanın her biri için iki niyet cümlesi üretilmiştir")
    void everyCaseHasTwoIntents() {
        assertThat(cases).hasSize(100);
        assertThat(cases).allSatisfy(c ->
                assertThat(c.intents()).as(c.id()).hasSize(2).doesNotHaveDuplicates());
        assertThat(cases.stream().mapToInt(c -> c.intents().size()).sum()).isEqualTo(200);
    }

    @Test
    @DisplayName("Vaka kimlikleri benzersiz, kalıp ve niyet türü dağılımı beklendiği gibi")
    void identifiersAndDistributionAreSound() {
        assertThat(cases).extracting(TranslationCase::id).doesNotHaveDuplicates();

        Map<String, Long> byType = cases.stream().collect(
                Collectors.groupingBy(TranslationCase::intentType, Collectors.counting()));
        assertThat(byType).containsEntry("ekleme", 88L).containsEntry("silme", 12L);

        Map<String, Long> byStatus = cases.stream().collect(
                Collectors.groupingBy(TranslationCase::expectedStatus, Collectors.counting()));
        assertThat(byStatus).containsEntry("tamam", 84L).containsEntry("belirsiz", 16L);

        assertThat(cases).extracting(TranslationCase::pattern).doesNotContain("", (String) null);
    }

    @Test
    @DisplayName("Beklenen çıktılar kendi şemasından geçer: tamam ise kural var, belirsiz ise yok")
    void expectedOutputsAreWellFormed() {
        Inventory inventory = TranslationCaseFiles.inventory();
        for (TranslationCase c : cases) {
            if (c.expectsAmbiguous()) {
                assertThat(c.expectedRules()).as("%s belirsiz, kural olmamalı", c.id()).isEmpty();
            } else {
                assertThat(c.expectedRules()).as("%s için kural bekleniyor", c.id()).isNotEmpty();
                // Doğrulayıcıdan geçemeyen bir beklenen çıktı, ölçümü sessizce bozardı.
                assertThat(TranslationScorer.resolveExpected(c, inventory))
                        .as("%s beklenen çıktısı çözülebilmeli", c.id())
                        .hasSize(c.expectedRules().size());
            }
        }
    }

    @Test
    @DisplayName("Silme vakalarında aktif kurallar verilmiştir; beklenen kural \"islem\": \"sil\" taşır ve onların içindedir")
    void deletionCasesCarryActiveRules() {
        List<TranslationCase> deletions = cases.stream().filter(TranslationCase::isDeletion).toList();
        assertThat(deletions).hasSize(12);

        for (TranslationCase c : deletions) {
            assertThat(c.activeRules()).as("%s aktif kuralları", c.id()).isNotEmpty();
            assertThat(c.expectedRules()).as("%s silinecek kural", c.id()).hasSize(1);
            Map<String, Object> expected = new java.util.LinkedHashMap<>(c.expectedRules().get(0));
            assertThat(expected.remove("islem")).as("%s: silme işlemi", c.id()).isEqualTo("sil");
            assertThat(c.activeRules())
                    .as("%s: silinecek kural aktif kurallar arasında olmalı", c.id())
                    .contains(expected);
        }
    }

    @Test
    @DisplayName("Ekleme vakalarında aktif kural listesi boştur")
    void additionCasesHaveNoActiveRules() {
        assertThat(cases.stream().filter(c -> !c.isDeletion()))
                .allSatisfy(c -> assertThat(c.activeRules()).as(c.id()).isEmpty());
    }

    @Test
    @DisplayName("Rapor klasörü ve veri klasörü çözümlenebilir")
    void directoriesResolve() {
        assertThat(TranslationCaseFiles.dataDirectory()).exists();
        assertThat(TranslationCaseFiles.dataDirectory().resolve("ceviri")).exists();
        assertThat(TranslationCaseFiles.reportDirectory()).isNotNull();
    }
}

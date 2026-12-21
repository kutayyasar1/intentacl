package com.intentacl.adapter;

import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gerçek Ryu'ya karşı entegrasyon testi (docs/ryu-deneme-notlari.md 9. bölüm, ikinci madde):
 * 6.1'deki iki kuralı Java'dan uygular, listeler ve siler.
 *
 * <p>Varsayılan olarak <strong>atlanır</strong>; yalnızca denetleyicinin adresi verilince çalışır:
 * <pre>
 * .\mvnw.cmd -pl backend -am test -Dtest=RyuIntegrationTest ^
 *     -Dintentacl.ryu.base-url=http://192.168.1.50:8080 ^
 *     -Dsurefire.failIfNoSpecifiedTests=false
 * </pre>
 *
 * <p>Sanal makinede önce Ryu ve Mininet çalışıyor olmalı (notların 5. bölümündeki sıra). Test,
 * kendi eklediği kuralları sonunda siler; ağda başka kural bırakmaz. Mininet'teki trafik
 * denetimleri (notların 7. bölümü) bu testin kapsamı dışındadır; onları doğrulama ajanı (YB-14)
 * yapacaktır.
 */
@EnabledIfSystemProperty(named = RyuIntegrationTest.BASE_URL_PROPERTY, matches = ".+")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RyuIntegrationTest {

    static final String BASE_URL_PROPERTY = "intentacl.ryu.base-url";

    private static final AclRule ALLOW_443 =
            AclRule.of("c1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");
    private static final AclRule DENY_REST =
            AclRule.of("c2", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any");

    /** Ağdaki anahtar sayısı: {@code switch-id=all} ile her kural her anahtara ayrı kopya olarak yazılır. */
    private static int switchCount(RyuFirewallAdapter adapter) {
        return (int) adapter.listRules().stream().map(ControllerRule::switchId).distinct().count();
    }

    private static RyuFirewallAdapter adapter() {
        RyuProperties properties = RyuProperties.DEFAULTS
                .withBaseUrl(System.getProperty(BASE_URL_PROPERTY));
        return new RyuFirewallAdapter(properties, ControllerCallLog.slf4j());
    }

    @Test
    @Order(1)
    @DisplayName("Modül etkinleştirilir, varsayılan politika kuralı eklenir ve hazırlık yinelenebilir")
    void prepareIsIdempotent() {
        RyuFirewallAdapter adapter = adapter();
        ControllerRule first = adapter.prepare();
        assertTrue(first.rule().isDefaultPolicy(), first.describe());
        assertEquals(AclRule.DEFAULT_POLICY_PRIORITY, first.rule().priority());

        // İkinci çağrıda modül zaten açık; Ryu bunu failure bildirse de hata olmamalı
        // (SDD Çizelge 4.2) ve var olan kural yeniden eklenmemeli.
        ControllerRule second = adapter.prepare();
        assertEquals(first.controllerId(), second.controllerId(), "varsayılan kural yeniden eklenmemeli");
    }

    @Test
    @Order(2)
    @DisplayName("SRS 3.1 örneğinin iki kuralı uygulanır, listelenir ve silinir")
    void applyListAndDeleteSrsExample() {
        RyuFirewallAdapter adapter = adapter();
        adapter.prepare();
        int switches = switchCount(adapter);
        List<ControllerRule> added = new java.util.ArrayList<>();
        List<ControllerRule> notDeleted;
        try {
            added.addAll(adapter.addRule(ALLOW_443));
            added.addAll(adapter.addRule(DENY_REST));
            assertEquals(2 * switches, added.size(), "her kural her anahtarda bir denetleyici kuralına karşılık gelir");
            assertEquals(switches, added.stream().map(ControllerRule::switchId).distinct().count());

            List<ControllerRule> onController = adapter.listRules();
            for (ControllerRule expected : added) {
                assertTrue(onController.stream().anyMatch(r -> r.switchId().equals(expected.switchId())
                                && r.ruleId() == expected.ruleId()),
                        "eklenen kural listede yok: " + expected.describe());
            }
            // Sapma denetimi (FR-35) içeriğe göre eşleştirir: gönderilen ile okunan aynı olmalı.
            List<String> keys = onController.stream().map(r -> RyuRuleMapper.contentKey(r.rule())).toList();
            assertTrue(keys.contains(RyuRuleMapper.contentKey(ALLOW_443)), keys.toString());
            assertTrue(keys.contains(RyuRuleMapper.contentKey(DENY_REST)), keys.toString());
        } finally {
            // Temizlik her durumda denenir, ama sonucu asıl hatayı gizlemesin diye sonra denetlenir.
            notDeleted = adapter.deleteRules(added);
        }
        assertEquals(List.of(), notDeleted, "eklenen kurallar silinemedi; ağda kural kaldı");
        assertFalse(adapter.listRules().stream()
                        .anyMatch(r -> RyuRuleMapper.contentKey(r.rule()).equals(RyuRuleMapper.contentKey(ALLOW_443))),
                "silinen kural listede kalmamalı");
    }

    @Test
    @Order(3)
    @DisplayName("Olmayan kuralı silmek hata verir (HTTP 200 ama result failure)")
    void deletingMissingRuleFails() {
        RyuFirewallAdapter adapter = adapter();
        ControllerRule missing = new ControllerRule(
                adapter.prepare().switchId(), 60000,
                AclRule.of("60000", 1000, "ret", "any", "any", "any", "any"));
        ControllerException e = org.junit.jupiter.api.Assertions.assertThrows(
                ControllerException.class, () -> adapter.deleteRule(missing));
        assertTrue(e.reachable(), "denetleyiciye ulaşıldı, işlem reddedildi");
    }

    @Test
    @Order(4)
    @DisplayName("NFR-PER-03: 10 kurallık küme denetleyiciye 5 saniyenin altında uygulanır")
    void tenRulesAreAppliedWithinFiveSeconds() {
        RyuFirewallAdapter adapter = adapter();
        adapter.prepare();
        int switches = switchCount(adapter);
        List<AclRule> rules = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            rules.add(AclRule.of("p" + i, 1500 + i, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp",
                    String.valueOf(8001 + i)));
        }
        long worst = 0;
        long[] ms = new long[3];
        for (int run = 0; run < ms.length; run++) {
            List<ControllerRule> added = new java.util.ArrayList<>();
            List<ControllerRule> notDeleted;
            try {
                // Onayda iş akışının yaptığı denetleyici işi: ağı yeniden oku, kuralları yaz, ağı yeniden oku.
                long start = System.nanoTime();
                adapter.listRules();
                for (AclRule rule : rules) {
                    added.addAll(adapter.addRule(rule));
                }
                adapter.listRules();
                ms[run] = (System.nanoTime() - start) / 1_000_000;
                worst = Math.max(worst, ms[run]);
                assertEquals(10 * switches, added.size());
            } finally {
                notDeleted = adapter.deleteRules(added);
            }
            assertEquals(List.of(), notDeleted, "eklenen kurallar silinemedi; ağda kural kaldı");
        }
        System.out.printf("NFR-PER-03: 10 kural, %d anahtar, 3 koşu: %s ms; en kötü %d ms (eşik 5000 ms)%n",
                switches, java.util.Arrays.toString(ms), worst);
        assertTrue(worst < 5000, "en kötü süre " + worst + " ms");
    }
}

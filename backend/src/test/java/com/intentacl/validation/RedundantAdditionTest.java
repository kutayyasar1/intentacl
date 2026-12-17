package com.intentacl.validation;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.testutil.TestJson;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Aynı yanıttaki eklenecek kurallardan biri diğerini aynı eylemle kapsıyorsa model fazladan kural
 * yazmıştır; hata sayılır ve model yeniden dener. Canlı denemede görüldü: uzman "yalnızca HTTP
 * engellensin, diğer erişimler açık kalsın" dediği hâlde model HTTP kuralının yanına bütün TCP'yi
 * engelleyen bir kural daha yazmıştı ve onayda ikisi de ağa eklenmişti.
 */
class RedundantAdditionTest {

    private static final Inventory INVENTORY = new Inventory(List.of(
            new InventoryObject("guest_net", InventoryObjectType.SUBNET, "10.0.3.0/24", "misafir ağı"),
            new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10", "web sunucusu"),
            new InventoryObject("http", InventoryObjectType.SERVICE, "tcp/80", "HTTP"),
            new InventoryObject("https", InventoryObjectType.SERVICE, "tcp/443", "HTTPS")));

    private final IrValidator validator = new IrValidator();

    private static Map<String, Object> rule(int priority, String action, String proto, String port) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("oncelik", priority);
        m.put("eylem", action);
        m.put("kaynak", "guest_net");
        m.put("hedef", "web_server");
        m.put("protokol", proto);
        m.put("hedef_port", port);
        m.put("gerekce", "-");
        return m;
    }

    private static String rules(String... rules) {
        return "{\"durum\":\"tamam\",\"kurallar\":[" + String.join(",", rules) + "]}";
    }

    private static String add(int priority, String action, String proto, String port) {
        return "{\"oncelik\":" + priority + ",\"eylem\":\"" + action + "\",\"kaynak\":\"guest_net\","
                + "\"hedef\":\"web_server\",\"protokol\":\"" + proto + "\",\"hedef_port\":\"" + port
                + "\",\"gerekce\":\"x\"}";
    }

    private ValidationResult validate(String json, List<Map<String, Object>> active) {
        return validator.validate(TestJson.parse(json), INVENTORY, active);
    }

    private static List<IssueCode> errorCodes(ValidationResult r) {
        return r.errors().stream().map(ValidationIssue::code).toList();
    }

    @Test
    void anExtraBroaderRuleNextToTheRequestedOneIsRejected() {
        // Canlı denemedeki yanıt: HTTP (1010) ve bütün TCP (1000), ikisi de ret.
        ValidationResult r = validate(rules(add(1010, "ret", "tcp", "http"), add(1000, "ret", "tcp", "any")),
                List.of(rule(1000, "ret", "icmp", "any")));

        assertEquals(List.of(IssueCode.REDUNDANT_RULE), errorCodes(r));
        ValidationIssue issue = r.errors().get(0);
        assertEquals("kurallar[1]", issue.path());
        assertTrue(issue.message().contains("kurallar[0] ile aynı eylemde (ret)"), issue.message());
        assertTrue(issue.message().contains("uzman gerekçesinin"), issue.message());
        assertTrue(r.rules().isEmpty());
    }

    @Test
    void sameMatchWithDifferentPrioritiesIsRedundantToo() {
        ValidationResult r = validate(rules(add(1000, "ret", "icmp", "any"), add(1100, "ret", "icmp", "any")), null);
        assertEquals(List.of(IssueCode.REDUNDANT_RULE), errorCodes(r));
    }

    @Test
    void samePriorityCoveringRuleIsRedundant() {
        ValidationResult r = validate(rules(add(1000, "ret", "any", "any"), add(1000, "ret", "icmp", "any")),
                List.of());
        assertEquals(List.of(IssueCode.REDUNDANT_RULE), errorCodes(r));
    }

    @Test
    void separateServicesAreNotRedundant() {
        ValidationResult r = validate(rules(add(1000, "ret", "tcp", "http"), add(1000, "ret", "tcp", "https")),
                List.of());
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(2, r.rules().size());
    }

    @Test
    void anExceptionWithTheOppositeActionIsNotRedundant() {
        // HTTP'ye izin, geri kalan TCP'ye ret: bilinçli istisna (genelleme), gereksizlik değil.
        ValidationResult r = validate(rules(add(1100, "izin", "tcp", "http"), add(1000, "ret", "tcp", "any")),
                List.of());
        assertTrue(r.isValid(), r.issues().toString());
    }

    @Test
    void anOppositeActiveRuleInBetweenKeepsBothRulesMeaningful() {
        // Ağda 1050'de HTTP izni var: 1100'deki HTTP reddi onu geçersiz kılıyor, 1000'deki TCP reddi kılmıyor.
        ValidationResult r = validate(rules(add(1100, "ret", "tcp", "http"), add(1000, "ret", "tcp", "any")),
                List.of(rule(1050, "izin", "tcp", "http")));
        assertTrue(r.isValid(), r.issues().toString());
    }

    @Test
    void anActiveRuleDeletedInTheSameAnswerDoesNotCount() {
        // Aradaki izin kuralı aynı yanıtta siliniyor; kalan iki ret kuralından biri gereksiz.
        String delete = "{\"oncelik\":1050,\"eylem\":\"izin\",\"kaynak\":\"guest_net\",\"hedef\":\"web_server\","
                + "\"protokol\":\"tcp\",\"hedef_port\":\"http\",\"gerekce\":\"x\",\"islem\":\"sil\"}";
        ValidationResult r = validate(rules(delete, add(1100, "ret", "tcp", "http"), add(1000, "ret", "tcp", "any")),
                List.of(rule(1050, "izin", "tcp", "http")));
        assertEquals(List.of(IssueCode.REDUNDANT_RULE), errorCodes(r));
        assertEquals("kurallar[2]", r.errors().get(0).path());
    }

    @Test
    void aSingleAdditionNextToADeleteIsChecked() {
        String delete = "{\"oncelik\":1000,\"eylem\":\"ret\",\"kaynak\":\"guest_net\",\"hedef\":\"web_server\","
                + "\"protokol\":\"icmp\",\"hedef_port\":\"any\",\"gerekce\":\"x\",\"islem\":\"sil\"}";
        ValidationResult r = validate(rules(delete, add(1000, "ret", "tcp", "http")),
                List.of(rule(1000, "ret", "icmp", "any")));
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(2, r.rules().size());
    }
}

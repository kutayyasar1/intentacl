package com.intentacl.validation;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.rule.AclRule;
import com.intentacl.testutil.TestJson;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IrValidatorTest {

    private static final Inventory INVENTORY = new Inventory(List.of(
            new InventoryObject("guest_net", InventoryObjectType.SUBNET, "10.0.3.0/24", "misafir Wi-Fi ağı"),
            new InventoryObject("mgmt_net", InventoryObjectType.SUBNET, "10.0.9.0/24", "yönetim ağı"),
            new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10", "web sunucusu"),
            new InventoryObject("accounting", InventoryObjectType.HOST, "10.0.2.10", "muhasebe sunucusu"),
            new InventoryObject("https", InventoryObjectType.SERVICE, "tcp/443", "HTTPS"),
            new InventoryObject("dns", InventoryObjectType.SERVICE, "udp/53", "DNS"),
            new InventoryObject("web_alt", InventoryObjectType.SERVICE, "tcp/8000-8080", "alternatif web portları")));

    private final IrValidator validator = new IrValidator();

    private ValidationResult validate(String json) {
        return validator.validate(TestJson.parse(json), INVENTORY);
    }

    /** Tek kurallı bir yanıt; verilen alanlar varsayılanların üzerine yazılır. */
    private ValidationResult validateRule(String fields) {
        String base = """
                "oncelik": 1000, "eylem": "ret", "kaynak": "guest_net", "hedef": "web_server",
                "protokol": "tcp", "hedef_port": "443", "gerekce": "test"
                """;
        return validate("{\"durum\": \"tamam\", \"kurallar\": [{" + merge(base, fields) + "}]}");
    }

    /** Basit birleştirme: fields içindeki anahtarlar base'dekilerin yerine geçer. */
    private static String merge(String base, String fields) {
        if (fields.isBlank()) {
            return base;
        }
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> b = (java.util.Map<String, Object>) TestJson.parse("{" + base + "}");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> f = (java.util.Map<String, Object>) TestJson.parse("{" + fields + "}");
        b.putAll(f);
        b.values().removeIf(v -> v instanceof String s && s.equals("__SIL__"));
        StringBuilder sb = new StringBuilder();
        for (var e : b.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append('"').append(e.getKey()).append("\": ").append(toJson(e.getValue()));
        }
        return sb.toString();
    }

    private static String toJson(Object v) {
        if (v instanceof String s) {
            return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        return String.valueOf(v);
    }

    private static List<IssueCode> errorCodes(ValidationResult r) {
        return r.errors().stream().map(ValidationIssue::code).toList();
    }

    // ------------------------------------------------------------------ geçerli çıktılar

    @Test
    void srsSection31ExampleIsValidAndNamesAreResolved() {
        ValidationResult r = validate("""
                {"durum": "tamam", "kurallar": [
                  {"oncelik": 1100, "eylem": "izin", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "tcp", "hedef_port": "https", "gerekce": "Misafirlerin web sunucusuna HTTPS erişimi"},
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "any", "hedef_port": "any", "gerekce": "Geri kalan her erişim engellenir"}
                ]}
                """);
        assertEquals(ValidationResult.Outcome.VALID, r.outcome(), r.issues().toString());
        assertTrue(r.issues().isEmpty(), r.issues().toString());
        assertEquals(2, r.rules().size());

        assertEquals(AclRule.of("c1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443"), r.rules().get(0).rule());
        assertEquals(AclRule.of("c2", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "any", "any"), r.rules().get(1).rule());
        assertEquals("guest_net", r.rules().get(0).sourceName());
        assertEquals("https", r.rules().get(0).portName());
        assertEquals("Misafirlerin web sunucusuna HTTPS erişimi", r.rules().get(0).rationale());
        assertEquals("", r.feedbackForLlm());
    }

    @Test
    void ambiguousResponseCarriesTheQuestion() {
        ValidationResult r = validate("""
                {"durum": "belirsiz", "soru": "Muhasebe sunucusuna hangi ağın erişimini kısıtlamak istiyorsunuz?"}
                """);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertEquals("Muhasebe sunucusuna hangi ağın erişimini kısıtlamak istiyorsunuz?", r.question());
        assertTrue(r.rules().isEmpty());

        ValidationResult withEmptyList = validate("{\"durum\": \"belirsiz\", \"soru\": \"Hangi ağ?\", \"kurallar\": []}");
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, withEmptyList.outcome());
    }

    @Test
    void integralDoublePriorityIsAccepted() {
        // JSON Schema'da "integer", 1000.0 değerini de kabul eder
        assertTrue(validateRule("\"oncelik\": 1000.0").isValid());
    }

    // ------------------------------------------------------------------ 1. aşama: şema

    @Test
    void rootMustBeAnObject() {
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("[]")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("\"tamam\"")));
    }

    @Test
    void statusIsRequiredAndRestricted() {
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("{\"soru\": \"x\"}")));
        ValidationResult r = validate("{\"durum\": \"ok\", \"kurallar\": []}");
        assertEquals("durum", r.errors().get(0).path());
    }

    @Test
    void okNeedsRulesAndAmbiguousNeedsQuestion() {
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("{\"durum\": \"tamam\"}")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("{\"durum\": \"tamam\", \"kurallar\": []}")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("{\"durum\": \"belirsiz\"}")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validate("{\"durum\": \"belirsiz\", \"soru\": \"   \"}")));
        ValidationResult rulesWithAmbiguous = validate("""
                {"durum": "belirsiz", "soru": "Hangi ağ?", "kurallar": [
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "any", "hedef_port": "any", "gerekce": "x"}]}
                """);
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(rulesWithAmbiguous));
        assertEquals("kurallar", rulesWithAmbiguous.errors().get(0).path());
    }

    @Test
    void unexpectedAndMissingFieldsAreReported() {
        ValidationResult extraRoot = validate("""
                {"durum": "tamam", "aciklama": "x", "kurallar": [
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "any", "hedef_port": "any", "gerekce": "x"}]}
                """);
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(extraRoot));
        assertEquals("aciklama", extraRoot.errors().get(0).path());

        ValidationResult extraField = validateRule("\"yon\": \"giris\"");
        assertEquals("kurallar[0].yon", extraField.errors().get(0).path());

        ValidationResult missing = validateRule("\"gerekce\": \"__SIL__\", \"eylem\": \"__SIL__\"");
        assertEquals(2, missing.errors().size());
        assertTrue(missing.errors().stream().anyMatch(i -> i.path().equals("kurallar[0].eylem")));
        assertTrue(missing.errors().stream().anyMatch(i -> i.path().equals("kurallar[0].gerekce")));
    }

    @Test
    void wrongTypesAndEnumValuesAreReported() {
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"oncelik\": \"1000\"")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"oncelik\": 1000.5")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"eylem\": \"allow\"")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"protokol\": \"TCP\"")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"hedef_port\": 443")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"kaynak\": \"Guest_Net\"")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"gerekce\": \"\"")));
        assertEquals(List.of(IssueCode.SCHEMA),
                errorCodes(validate("{\"durum\": \"tamam\", \"kurallar\": \"x\"}")));
        assertEquals(List.of(IssueCode.SCHEMA),
                errorCodes(validate("{\"durum\": \"tamam\", \"kurallar\": [42]}")));
    }

    @Test
    void tooManyRulesIsAnError() {
        StringBuilder rules = new StringBuilder();
        for (int i = 0; i < 21; i++) {
            if (i > 0) {
                rules.append(',');
            }
            rules.append("{\"oncelik\": ").append(1000 + i).append(", \"eylem\": \"ret\", \"kaynak\": \"guest_net\", "
                    + "\"hedef\": \"web_server\", \"protokol\": \"any\", \"hedef_port\": \"any\", \"gerekce\": \"x\"}");
        }
        ValidationResult r = validate("{\"durum\": \"tamam\", \"kurallar\": [" + rules + "]}");
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(r));
    }

    // ------------------------------------------------------------------ 2. aşama: değerler

    @Test
    void priorityRangeExcludesDefaultPolicyAndRyuReserved() {
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"oncelik\": 1")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"oncelik\": 65534")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"oncelik\": 0")));
        assertTrue(validateRule("\"oncelik\": 2").isValid());
        assertTrue(validateRule("\"oncelik\": 65533").isValid());
    }

    @Test
    void invalidAddressesAndPortsAreReported() {
        // SRS FR-16
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"kaynak\": \"10.0.3.5/24\"")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef\": \"10.0.300.1\"")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef_port\": \"0\"")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef_port\": \"70000\"")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef_port\": \"8080-8000\"")));
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(validateRule("\"hedef_port\": \"443,80\"")));
    }

    @Test
    void namesMustBeUsedInTheRightField() {
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef\": \"https\"")));
        assertEquals(List.of(IssueCode.INVALID_VALUE), errorCodes(validateRule("\"hedef_port\": \"web_server\"")));
    }

    @Test
    void unknownNamesLeadToAClarificationQuestion() {
        // SRS FR-05, SDD Çizelge 4.2
        ValidationResult r = validateRule("\"kaynak\": \"hr_net\", \"hedef_port\": \"smtp\"");
        assertEquals(List.of(IssueCode.UNKNOWN_NAME, IssueCode.UNKNOWN_NAME), errorCodes(r));
        String q = r.unknownNameQuestion().orElseThrow();
        assertTrue(q.contains("'hr_net'") && q.contains("'smtp'"), q);
        assertTrue(r.errors().get(0).message().contains("guest_net"), "Mesaj tanımlı adları listelemeli");

        // Başka bir hata da varsa soru üretilmez; LLM'e geri bildirimle yeniden denenir
        ValidationResult mixed = validateRule("\"kaynak\": \"hr_net\", \"oncelik\": 1");
        assertTrue(mixed.unknownNameQuestion().isEmpty());
    }

    // ------------------------------------------------------------------ 3. aşama: tutarlılık

    @Test
    void portIsNotAllowedForIcmpOrAny() {
        // SRS FR-17
        assertEquals(List.of(IssueCode.INCONSISTENT), errorCodes(validateRule("\"protokol\": \"icmp\"")));
        assertEquals(List.of(IssueCode.INCONSISTENT), errorCodes(validateRule("\"protokol\": \"any\", \"hedef_port\": \"https\"")));
        assertTrue(validateRule("\"protokol\": \"icmp\", \"hedef_port\": \"any\"").isValid());
    }

    @Test
    void serviceProtocolMustMatch() {
        assertEquals(List.of(IssueCode.INCONSISTENT), errorCodes(validateRule("\"protokol\": \"tcp\", \"hedef_port\": \"dns\"")));
        ValidationResult ok = validateRule("\"protokol\": \"udp\", \"hedef_port\": \"dns\"");
        assertTrue(ok.isValid());
        assertEquals("53", ok.rules().get(0).rule().destinationPort().toString());
    }

    @Test
    void portRangesAreLimitedAndExpansionIsWarned() {
        ValidationResult range = validateRule("\"hedef_port\": \"web_alt\"");
        assertTrue(range.isValid());
        assertEquals(1, range.warnings().size());
        assertEquals(IssueCode.PORT_RANGE_EXPANSION, range.warnings().get(0).code());
        assertTrue(range.warnings().get(0).message().contains("81"));

        assertEquals(List.of(IssueCode.CONTROLLER_LIMIT), errorCodes(validateRule("\"hedef_port\": \"1000-2000\"")));
        IrValidator lenient = new IrValidator(new ValidationOptions(20, 2000));
        assertTrue(lenient.validate(TestJson.parse("""
                {"durum": "tamam", "kurallar": [{"oncelik": 1000, "eylem": "ret", "kaynak": "guest_net",
                 "hedef": "web_server", "protokol": "tcp", "hedef_port": "1000-2000", "gerekce": "x"}]}
                """), INVENTORY).isValid());
    }

    @Test
    void duplicateRulesAreReported() {
        ValidationResult r = validate("""
                {"durum": "tamam", "kurallar": [
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "tcp", "hedef_port": "https", "gerekce": "a"},
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "10.0.3.0/24", "hedef": "web_server",
                   "protokol": "tcp", "hedef_port": "443", "gerekce": "b"}
                ]}
                """);
        assertEquals(List.of(IssueCode.DUPLICATE_RULE), errorCodes(r));
        assertEquals("kurallar[1]", r.errors().get(0).path());
        assertTrue(r.errors().get(0).message().contains("kurallar[0]"));
    }

    // ------------------------------------------------------------------ uyarılar

    @Test
    void addressLiteralsOutsideInventoryAreWarnings() {
        // SRS FR-18
        ValidationResult outside = validateRule("\"hedef\": \"192.168.5.0/24\"");
        assertTrue(outside.isValid());
        assertEquals(IssueCode.NOT_IN_INVENTORY, outside.warnings().get(0).code());

        ValidationResult inside = validateRule("\"kaynak\": \"10.0.3.0/25\"");
        assertTrue(inside.isValid());
        assertTrue(inside.warnings().isEmpty());
    }

    @Test
    void anyToAnyIsABroadRuleWarning() {
        ValidationResult r = validateRule("\"kaynak\": \"any\", \"hedef\": \"any\", \"protokol\": \"any\", \"hedef_port\": \"any\"");
        assertTrue(r.isValid());
        assertEquals(List.of(IssueCode.BROAD_RULE), r.warnings().stream().map(ValidationIssue::code).toList());
    }

    // ------------------------------------------------------------------ geri bildirim

    @Test
    void allErrorsAreCollectedInOneRunAndFormattedForTheLlm() {
        // SDD 5.4: tüm hatalar tek seferde döndürülür; SRS FR-10: hata ayrıntısı LLM'e gönderilir
        ValidationResult r = validate("""
                {"durum": "tamam", "kurallar": [
                  {"oncelik": "yuksek", "eylem": "allow", "kaynak": "guest_net", "hedef": "web_server",
                   "protokol": "icmp", "hedef_port": "443", "gerekce": "a"},
                  {"oncelik": 1000, "eylem": "ret", "kaynak": "hr_net", "hedef": "web_server",
                   "protokol": "tcp", "hedef_port": "70000", "gerekce": "b"}
                ]}
                """);
        assertEquals(ValidationResult.Outcome.INVALID, r.outcome());
        assertEquals(List.of(IssueCode.SCHEMA, IssueCode.SCHEMA, IssueCode.INCONSISTENT,
                IssueCode.UNKNOWN_NAME, IssueCode.INVALID_VALUE), errorCodes(r));
        assertTrue(r.rules().isEmpty());
        assertNull(r.question());

        String feedback = r.feedbackForLlm();
        assertTrue(feedback.contains("kurallar[0].oncelik"), feedback);
        assertTrue(feedback.contains("kurallar[1].kaynak"), feedback);
        assertTrue(feedback.contains("kurallar[1].hedef_port"), feedback);
        assertFalse(r.unknownNameQuestion().isPresent());
    }
}

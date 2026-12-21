package com.intentacl.validation;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.testutil.TestJson;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ara temsildeki "islem" alanı ve silme hedeflerinin bulunması (SRS FR-14). */
class DeleteOperationTest {

    private static final Inventory INVENTORY = new Inventory(List.of(
            new InventoryObject("guest_net", InventoryObjectType.SUBNET, "10.0.3.0/24", "misafir ağı"),
            new InventoryObject("lab_net", InventoryObjectType.SUBNET, "10.0.4.0/24", "laboratuvar ağı"),
            new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10", "web sunucusu"),
            new InventoryObject("db_server", InventoryObjectType.HOST, "10.0.1.20", "veritabanı"),
            new InventoryObject("ssh", InventoryObjectType.SERVICE, "tcp/22", "SSH"),
            new InventoryObject("http", InventoryObjectType.SERVICE, "tcp/80", "HTTP")));

    private final IrValidator validator = new IrValidator();

    private static Map<String, Object> rule(int priority, String action, String src, String dst, String proto,
                                            String port) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("oncelik", priority);
        m.put("eylem", action);
        m.put("kaynak", src);
        m.put("hedef", dst);
        m.put("protokol", proto);
        m.put("hedef_port", port);
        m.put("gerekce", "test");
        return m;
    }

    /** Silme vakalarındaki gibi üç aktif kural. */
    private static final List<Map<String, Object>> ACTIVE = List.of(
            rule(1000, "ret", "lab_net", "web_server", "tcp", "http"),
            rule(1100, "ret", "lab_net", "db_server", "tcp", "ssh"),
            rule(1200, "ret", "guest_net", "web_server", "any", "any"));

    private ValidationResult validate(String json, List<Map<String, Object>> active) {
        return validator.validate(TestJson.parse(json), INVENTORY, active);
    }

    private static List<IssueCode> errorCodes(ValidationResult r) {
        return r.errors().stream().map(ValidationIssue::code).toList();
    }

    private static List<IssueCode> warningCodes(ValidationResult r) {
        return r.warnings().stream().map(ValidationIssue::code).toList();
    }

    @Test
    void operationDefaultsToAdd() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"x"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(RuleOperation.ADD, r.rules().get(0).operation());
        assertNull(r.rules().get(0).deleteTargetIndex());
    }

    @Test
    void explicitAddIsAccepted() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"x","islem":"ekle"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(RuleOperation.ADD, r.rules().get(0).operation());
    }

    @Test
    void deleteFindsTheActiveRuleByMeaning() {
        // Model hizmet adı yerine port numarası yazmış: anlam aynı, eşleşmeli.
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1100,"eylem":"ret","kaynak":"lab_net",
                 "hedef":"db_server","protokol":"tcp","hedef_port":"22","gerekce":"x","islem":"sil"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
        CandidateRule c = r.rules().get(0);
        assertTrue(c.isDelete());
        assertEquals(1, c.deleteTargetIndex());
    }

    @Test
    void deleteWithWrongPriorityStillMatchesWhenTheRuleItselfIsClear() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"web_server","protokol":"any","hedef_port":"any","gerekce":"x","islem":"sil"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(2, r.rules().get(0).deleteTargetIndex());
    }

    @Test
    void deleteOfARuleThatIsNotInTheNetworkAsksTheUserInsteadOfRetrying() {
        // v10: eşleşme yoksa model yeniden denenmez (uydurma riskini artırıyordu); kullanıcıya aynı
        // kaynak–hedef arasındaki kurallar gösterilerek sorulur.
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"izin","kaynak":"lab_net",
                 "hedef":"db_server","protokol":"tcp","hedef_port":"ssh","gerekce":"x","islem":"sil"}]}""", ACTIVE);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertEquals(List.of(IssueCode.DELETE_TARGET_MISSING), warningCodes(r));
        assertEquals("kurallar[0]", r.warnings().get(0).path());
        assertTrue(r.question().contains("Ağda bu tarife uyan bir kural yok: izin lab_net → db_server tcp/ssh"),
                r.question());
        assertTrue(r.question().contains("[1100] ret lab_net → db_server tcp/ssh"), r.question());
        assertTrue(r.rules().isEmpty());
    }

    @Test
    void missingTargetWithNoRuleBetweenThePairSaysSo() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"guest_net","hedef":"db_server"}]}""", ACTIVE);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertTrue(r.question().contains("Bu kaynak ile hedef arasında hiç kural yok"), r.question());
    }

    @Test
    void deleteMayDescribeTheRuleWithoutCopyingIt() {
        // Yalnızca kaynak, hedef ve hizmet: eylem, öncelik ve gerekçe yazılmadı. Eşleşen aktif kural adayın
        // yerine geçer; puanlama ve plan gerçek kuralı görür.
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"lab_net","hedef":"db_server",
                 "protokol":"tcp","hedef_port":"ssh"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
        CandidateRule c = r.rules().get(0);
        assertEquals(1, c.deleteTargetIndex());
        assertEquals(1100, c.rule().priority());
        assertEquals(com.intentacl.rule.Action.DENY, c.rule().action());
        assertEquals("ssh", c.portName());
        assertEquals("-", c.rationale());
    }

    @Test
    void serviceAloneImpliesItsProtocolAndSourceDestinationAloneMatchesAUniqueRule() {
        ValidationResult byService = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"lab_net","hedef":"web_server",
                 "hedef_port":"http"}]}""", ACTIVE);
        assertEquals(0, byService.rules().get(0).deleteTargetIndex());
        ValidationResult byPair = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"guest_net","hedef":"web_server"}]}""", ACTIVE);
        assertEquals(2, byPair.rules().get(0).deleteTargetIndex());
        assertEquals("any", byPair.rules().get(0).portName());
    }

    @Test
    void writtenActionMustMatch() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","eylem":"izin","kaynak":"lab_net","hedef":"web_server"}]}""",
                ACTIVE);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
    }

    @Test
    void pairWithSeveralRulesAndNoServiceAsksWhichOne() {
        List<Map<String, Object>> two = List.of(
                rule(1000, "ret", "lab_net", "web_server", "tcp", "http"),
                rule(1100, "izin", "lab_net", "web_server", "tcp", "ssh"));
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"lab_net","hedef":"web_server"}]}""", two);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertEquals(List.of(IssueCode.DELETE_TARGET_AMBIGUOUS), warningCodes(r));
        assertTrue(r.question().contains("[1000] ret lab_net → web_server tcp/http; [1100] izin lab_net → web_server tcp/ssh"),
                r.question());
    }

    @Test
    void portNumberWithoutProtocolIsAnError() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"islem":"sil","kaynak":"lab_net","hedef":"web_server",
                 "hedef_port":"80"}]}""", ACTIVE);
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(r));
        assertEquals("kurallar[0].protokol", r.errors().get(0).path());
    }

    @Test
    void additionsStillNeedEveryField() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"kaynak":"lab_net","hedef":"web_server"}]}""", ACTIVE);
        assertEquals(ValidationResult.Outcome.INVALID, r.outcome());
        assertEquals(5, errorCodes(r).size(), r.errors().toString());
    }

    @Test
    void withoutActiveRulesDeleteTargetsAreNotResolved() {
        ValidationResult r = validator.validate(TestJson.parse("""
                {"durum":"tamam","kurallar":[{"oncelik":1100,"eylem":"ret","kaynak":"lab_net",
                 "hedef":"db_server","protokol":"tcp","hedef_port":"ssh","gerekce":"x","islem":"sil"}]}"""), INVENTORY);
        assertTrue(r.isValid(), r.issues().toString());
        assertTrue(r.rules().get(0).isDelete());
        assertNull(r.rules().get(0).deleteTargetIndex());
    }

    @Test
    void unknownOperationIsASchemaError() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"x","islem":"kaldir"}]}""", ACTIVE);
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(r));
        assertEquals("kurallar[0].islem", r.errors().get(0).path());
        ValidationResult notText = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"x","islem":1}]}""", ACTIVE);
        assertEquals(List.of(IssueCode.SCHEMA), errorCodes(notText));
    }

    @Test
    void exactPriorityMatchesAreAssignedBeforeApproximateOnes() {
        // Codex incelemesinde bulunan durum: aynı içerikli iki aktif kural (100 ve 200) ve
        // öncelikleri 150 ve 100 olan iki silme isteği. 100'lük istek kendi tam eşini almalı.
        List<Map<String, Object>> twins = List.of(
                rule(100, "ret", "lab_net", "web_server", "tcp", "http"),
                rule(200, "ret", "lab_net", "web_server", "tcp", "http"));
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[
                 {"oncelik":150,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"http","gerekce":"x","islem":"sil"},
                 {"oncelik":100,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"http","gerekce":"x","islem":"sil"}]}""", twins);
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(1, r.rules().get(0).deleteTargetIndex());
        assertEquals(0, r.rules().get(1).deleteTargetIndex());
    }

    @Test
    void ambiguousApproximateMatchIsRejectedInsteadOfGuessed() {
        // İçeriği aynı iki aktif kural (100 ve 200) ve önceliği hiçbirine uymayan (150) bir silme isteği.
        List<Map<String, Object>> twins = List.of(
                rule(100, "ret", "lab_net", "web_server", "tcp", "http"),
                rule(200, "ret", "lab_net", "web_server", "tcp", "http"));
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":150,"eylem":"ret","kaynak":"lab_net",
                 "hedef":"web_server","protokol":"tcp","hedef_port":"http","gerekce":"x","islem":"sil"}]}""", twins);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertEquals(List.of(IssueCode.DELETE_TARGET_AMBIGUOUS), warningCodes(r));
        assertTrue(r.question().contains("[100] ret") && r.question().contains("[200] ret"), r.question());
    }

    @Test
    void exactMatchUsesTheOriginalPriorityNotTheClampedOne() {
        // 65534 izinli aralığa kırpıldığında 65533 olur; yine de 65533'lük istek kendi tam eşini almalı.
        List<Map<String, Object>> twins = List.of(
                rule(65534, "ret", "lab_net", "web_server", "tcp", "http"),
                rule(65533, "ret", "lab_net", "web_server", "tcp", "http"));
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":65533,"eylem":"ret","kaynak":"lab_net",
                 "hedef":"web_server","protokol":"tcp","hedef_port":"http","gerekce":"x","islem":"sil"}]}""", twins);
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(1, r.rules().get(0).deleteTargetIndex());
    }

    @Test
    void twoDeletesCannotClaimTheSameActiveRule() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[
                 {"oncelik":1000,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"http","gerekce":"x","islem":"sil"},
                 {"oncelik":1001,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"80","gerekce":"x","islem":"sil"}]}""", ACTIVE);
        assertEquals(ValidationResult.Outcome.AMBIGUOUS, r.outcome());
        assertEquals(List.of(IssueCode.DELETE_TARGET_MISSING), warningCodes(r));
        assertEquals("kurallar[1]", r.warnings().get(0).path());
    }

    @Test
    void activeRulesOutsideTheIntentAclPriorityRangeOrWithoutRationaleStillMatch() {
        Map<String, Object> reserved = rule(65534, "ret", "lab_net", "web_server", "tcp", "http");
        reserved.remove("gerekce");
        reserved.put("kimlik", "0000000000000001/7");
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"lab_net",
                 "hedef":"web_server","protokol":"tcp","hedef_port":"http","gerekce":"x","islem":"sil"}]}""",
                List.of(reserved));
        assertTrue(r.isValid(), r.issues().toString());
        assertEquals(0, r.rules().get(0).deleteTargetIndex());
    }

    @Test
    void activeRuleWithAnUnknownNameNeverMatches() {
        Map<String, Object> stale = rule(1000, "ret", "printer_net", "web_server", "any", "any");
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"web_server","protokol":"any","hedef_port":"any","gerekce":"x","islem":"sil"}]}""",
                List.of(stale));
        assertEquals(List.of(IssueCode.DELETE_TARGET_MISSING), warningCodes(r));
    }

    @Test
    void addAndDeleteOfTheSameRuleAreNotDuplicates() {
        ValidationResult r = validate("""
                {"durum":"tamam","kurallar":[
                 {"oncelik":1000,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"http","gerekce":"x","islem":"sil"},
                 {"oncelik":1000,"eylem":"ret","kaynak":"lab_net","hedef":"web_server","protokol":"tcp",
                  "hedef_port":"http","gerekce":"x"}]}""", ACTIVE);
        assertTrue(r.isValid(), r.issues().toString());
    }

    @Test
    void candidateRuleInvariants() {
        CandidateRule add = validate("""
                {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",
                 "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"x"}]}""", ACTIVE).rules().get(0);
        assertThrows(IllegalArgumentException.class, () -> new CandidateRule(add.rule(), "a", "b", "any", "x",
                RuleOperation.ADD, 0));
        assertThrows(IllegalArgumentException.class, () -> new CandidateRule(add.rule(), "a", "b", "any", "x",
                RuleOperation.DELETE, -1));
        assertThrows(NullPointerException.class, () -> new CandidateRule(add.rule(), "a", "b", "any", "x",
                null, null));
    }

    @Test
    void operationValuesRoundTrip() {
        for (RuleOperation op : RuleOperation.values()) {
            assertEquals(op, RuleOperation.fromIr(op.irValue()));
        }
        assertNull(RuleOperation.fromIr("kaldir"));
    }
}

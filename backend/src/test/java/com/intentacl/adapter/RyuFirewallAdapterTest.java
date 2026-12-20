package com.intentacl.adapter;

import com.intentacl.adapter.RyuStubServer.StubResponse;
import com.intentacl.rule.AclRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Bağdaştırıcının dosya tabanlı vakalarla sınanamayan davranışları: denetleyiciye hiç
 * ulaşılamaması, zaman aşımı, çağrı kaydının içeriği ve toplu silme.
 */
class RyuFirewallAdapterTest {

    private static final AclRule RULE =
            AclRule.of("c1", 1100, "izin", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443");

    private static StubResponse added(String switchId, int ruleId) {
        return StubResponse.json(List.of(Map.of("switch_id", switchId, "command_result",
                List.of(Map.of("result", "success", "details", "Rule added. : rule_id=" + ruleId)))));
    }

    private static StubResponse deleted(String switchId, int ruleId) {
        return StubResponse.json(List.of(Map.of("switch_id", switchId, "command_result",
                List.of(Map.of("result", "success", "details", "Rule deleted. : ruleID=" + ruleId)))));
    }

    // ------------------------------------------------------------------ erişilemeyen denetleyici

    @Test
    @DisplayName("HTTP 200 ama içi bozuk yanıt kayda başarısız yazılır, tek kez (FR-41)")
    void aBrokenSuccessResponseIsRecordedAsAFailureOnce() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            ControllerCallLog.Recording log = ControllerCallLog.recording();
            RyuFirewallAdapter adapter = new RyuFirewallAdapter(stub.properties(), log);
            // Kural listesinde switch_id yok
            stub.enqueue(StubResponse.json(List.of(Map.of("access_control_list", List.of()))));
            assertThrows(ControllerException.class, adapter::listRules);
            // Kural eklendi deniyor ama rule_id yok
            stub.enqueue(StubResponse.json(List.of(Map.of("switch_id", "0000000000000001", "command_result",
                    List.of(Map.of("result", "success", "details", "Rule added."))))));
            assertThrows(ControllerException.class, () -> adapter.addRule(
                    com.intentacl.rule.AclRule.of("r", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "icmp", "any")));
            assertEquals(2, log.calls().size(), log.calls().toString());
            assertFalse(log.calls().get(0).success());
            assertTrue(log.calls().get(0).detail().contains("switch_id yok"), log.calls().get(0).detail());
            assertFalse(log.calls().get(1).success());
            assertTrue(log.calls().get(1).detail().contains("rule_id okunamadı"), log.calls().get(1).detail());
            assertEquals(200, log.calls().get(1).httpStatus());
        }
    }

    @Test
    @DisplayName("Denetleyiciye ulaşılamazsa reachable=false olur (FR-34: küme ONAYLANDI kalır)")
    void unreachableControllerIsReported() throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        ControllerCallLog.Recording log = ControllerCallLog.recording();
        RyuFirewallAdapter adapter = new RyuFirewallAdapter(
                RyuProperties.DEFAULTS.withBaseUrl("http://127.0.0.1:" + freePort), log);

        ControllerException e = assertThrows(ControllerException.class, adapter::listRules);
        assertFalse(e.reachable(), "bağlantı kurulamadı");
        assertTrue(e.getMessage().contains("ulaşılamıyor"), e.getMessage());
        assertEquals(1, log.calls().size(), "ulaşılamayan çağrı da kaydedilir (FR-40)");
        ControllerCall call = log.calls().get(0);
        assertEquals(0, call.httpStatus());
        assertFalse(call.success());
        assertEquals(RyuFirewallAdapter.NAME, call.controller());
        assertFalse(e.call().success());
    }

    @Test
    @DisplayName("Zaman aşımında SRS COM-05 süresi hata iletisinde geçer")
    void timeoutMentionsConfiguredLimit() throws IOException {
        try (ServerSocket silent = new ServerSocket(0)) {
            RyuProperties properties = new RyuProperties("http://127.0.0.1:" + silent.getLocalPort(),
                    "all", Duration.ofMillis(250));
            ControllerCallLog.Recording log = ControllerCallLog.recording();
            RyuFirewallAdapter adapter = new RyuFirewallAdapter(properties, log);

            ControllerException e = assertThrows(ControllerException.class, adapter::listRules);
            assertFalse(e.reachable());
            assertEquals(1, log.calls().size());
            assertFalse(log.calls().get(0).success());
        }
    }

    // ------------------------------------------------------------------ çağrı kaydı

    @Test
    @DisplayName("Çağrı kaydı denetim kaydının (uygulama_kaydi) bütün alanlarını taşır")
    void callLogCarriesAuditFields() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            stub.enqueue(added("0000000000000001", 3));
            ControllerCallLog.Recording log = ControllerCallLog.recording();
            new RyuFirewallAdapter(stub.properties(), log).addRule(RULE);

            assertEquals(1, log.calls().size());
            ControllerCall call = log.calls().get(0);
            assertEquals("POST", call.method());
            assertEquals("/firewall/rules/all", call.path());
            assertEquals(200, call.httpStatus());
            assertTrue(call.success());
            assertTrue(call.requestBody().contains("\"tp_dst\""));
            assertTrue(call.detail().contains("rule_id=3"), call.detail());
            assertTrue(call.describe().contains("başarılı"), call.describe());
            Map<String, Object> json = call.toJson();
            assertEquals(List.of("denetleyici", "anahtar", "yontem", "yol", "istek", "http_durum", "yanit",
                    "basarili_mi", "aciklama", "sure_ms", "zaman"), List.copyOf(json.keySet()));
            assertEquals(Boolean.TRUE, json.get("basarili_mi"));
        }
    }

    @Test
    @DisplayName("Uzun yanıt gövdesi kayıtta kısaltılır")
    void longBodiesAreTruncated() {
        String body = "x".repeat(ControllerCall.MAX_BODY_IN_LOG + 50);
        assertTrue(ControllerCall.truncate(body).endsWith("karakter)"));
        assertEquals("kısa", ControllerCall.truncate("kısa"));
    }

    @Test
    @DisplayName("Günlüğe basan kayıt da çalışır")
    void slf4jLogDoesNotThrow() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            stub.enqueue(added("0000000000000001", 3));
            List<ControllerRule> added = new RyuFirewallAdapter(stub.properties(),
                    ControllerCallLog.slf4j()).addRule(RULE);
            assertEquals(1, added.size());
            assertEquals("0000000000000001/3", added.get(0).controllerId());
            assertTrue(added.get(0).describe().contains("izin"));
        }
    }

    // ------------------------------------------------------------------ toplu silme

    @Test
    @DisplayName("deleteRules kuralları ters sırada siler (FR-33)")
    void deleteRulesWorksInReverseOrder() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            stub.enqueue(deleted("0000000000000001", 8), deleted("0000000000000001", 7));
            ControllerCallLog.Recording log = ControllerCallLog.recording();
            ControllerAdapter adapter = new RyuFirewallAdapter(stub.properties(), log);

            List<ControllerRule> rules = List.of(
                    new ControllerRule("0000000000000001", 7, AclRule.of("7", 1200, "izin", "any", "any", "tcp", "8000")),
                    new ControllerRule("0000000000000001", 8, AclRule.of("8", 1200, "izin", "any", "any", "tcp", "8001")));
            assertEquals(List.of(), adapter.deleteRules(rules));
            assertEquals(List.of("{\"rule_id\":\"8\"}", "{\"rule_id\":\"7\"}"),
                    stub.received().stream().map(RyuStubServer.ReceivedRequest::body).toList());
        }
    }

    @Test
    @DisplayName("deleteRules silinemeyen kuralları döner, kalanları yine dener")
    void deleteRulesReportsFailures() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            stub.enqueue(StubResponse.text(400, "Rule is not exist."), deleted("0000000000000001", 7));
            ControllerAdapter adapter = new RyuFirewallAdapter(stub.properties(), ControllerCallLog.recording());

            ControllerRule r7 = new ControllerRule("0000000000000001", 7,
                    AclRule.of("7", 1200, "izin", "any", "any", "tcp", "8000"));
            ControllerRule r8 = new ControllerRule("0000000000000001", 8,
                    AclRule.of("8", 1200, "izin", "any", "any", "tcp", "8001"));
            assertEquals(List.of(r8), adapter.deleteRules(List.of(r7, r8)));
            assertEquals(2, stub.received().size(), "ilki başarısız olsa da ikincisi denenir");
        }
    }

    // ------------------------------------------------------------------ ayarlar ve sahte sunucu

    @Test
    @DisplayName("Ayarlar denetlenir ve adresin sonundaki eğik çizgi atılır")
    void propertiesAreValidated() {
        assertEquals("http://localhost:8080", new RyuProperties("http://localhost:8080/", "all",
                Duration.ofSeconds(10)).baseUrl());
        assertEquals(RyuProperties.DEFAULT_TIMEOUT, RyuProperties.DEFAULTS.timeout());
        assertThrows(IllegalArgumentException.class,
                () -> new RyuProperties(" ", "all", Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RyuProperties("http://x", "", Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RyuProperties("http://x", "all", Duration.ZERO));
    }

    @Test
    @DisplayName("Kural kimliği denetlenir")
    void controllerRuleIsValidated() {
        assertThrows(IllegalArgumentException.class, () -> new ControllerRule(" ", 1, RULE));
        assertThrows(IllegalArgumentException.class, () -> new ControllerRule("s1", -1, RULE));
    }

    @Test
    @DisplayName("Sahte sunucuda hazır yanıt kalmazsa fazladan istek açıkça görünür")
    void stubServerReportsUnexpectedRequests() {
        try (RyuStubServer stub = RyuStubServer.start()) {
            RyuFirewallAdapter adapter = new RyuFirewallAdapter(stub.properties(), ControllerCallLog.recording());
            ControllerException e = assertThrows(ControllerException.class, adapter::listRules);
            assertTrue(e.getMessage().contains("hazir yanit yok"), e.getMessage());
            assertEquals(0, stub.pendingResponses());
            stub.reset();
            assertEquals(0, stub.received().size());
        }
    }

    @Test
    @DisplayName("Varsayılan ayarlarla kurulan bağdaştırıcı localhost'a bakar")
    void withDefaults() {
        RyuFirewallAdapter adapter = RyuFirewallAdapter.withDefaults();
        assertEquals(RyuProperties.DEFAULT_BASE_URL, adapter.properties().baseUrl());
        assertEquals(RyuFirewallAdapter.NAME, adapter.name());
    }
}

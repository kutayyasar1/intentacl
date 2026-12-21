package com.intentacl.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.audit.AuditEvent;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditQuery;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.context.NetworkContext;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import com.intentacl.workflow.StatusEvent;
import com.intentacl.verification.AgentClient;
import com.intentacl.verification.InMemoryVerificationStore;
import com.intentacl.verification.VerificationException;
import com.intentacl.verification.VerificationService;
import com.intentacl.rule.Protocol;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** REST katmanı (YB-02): uç noktalar, yanıt biçimi ve hata kodları. */
class ChangeSetControllerTest {

    static final String ADD = "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":1000,\"eylem\":\"ret\","
            + "\"kaynak\":\"guest_net\",\"hedef\":\"db_server\",\"protokol\":\"any\",\"hedef_port\":\"any\","
            + "\"gerekce\":\"misafir veritabanına erişemez\"}]}";
    static final String BLOCKING = "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":1000,\"eylem\":\"ret\","
            + "\"kaynak\":\"any\",\"hedef\":\"web_server\",\"protokol\":\"tcp\",\"hedef_port\":\"ssh\","
            + "\"gerekce\":\"x\"}]}";

    /** Tek anahtarlı, bellekte çalışan denetleyici. */
    static final class Network implements ControllerAdapter {
        final List<ControllerRule> rules = new ArrayList<>(List.of(new ControllerRule("0000000000000001", 1,
                AclRule.of("v", 1, "izin", "any", "any", "any", "any"))));
        int next = 2;
        ControllerException failure;

        @Override
        public String name() {
            return "sahte";
        }

        @Override
        public ControllerRule prepare() {
            return rules.get(0);
        }

        @Override
        public List<ControllerRule> listRules() {
            if (failure != null) {
                throw failure;
            }
            return List.copyOf(rules);
        }

        @Override
        public List<ControllerRule> addRule(AclRule rule) {
            ControllerRule cr = new ControllerRule("0000000000000001", next++, rule);
            rules.add(cr);
            return List.of(cr);
        }

        @Override
        public List<ControllerRule> addRule(AclRule rule, String switchId) {
            return addRule(rule);
        }

        @Override
        public void deleteRule(ControllerRule rule) {
            rules.remove(rule);
        }
    }

    LlmProvider.Scripted llm = LlmProvider.scripted();
    Network network = new Network();
    InMemoryAuditLog auditLog = new InMemoryAuditLog();
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        NetworkContext context = new NetworkContext(
                NetworkContext.load(Path.of("../datasets/envanter.json"), null).inventory(),
                List.of(ProtectedFlow.of("k1", "Yönetimden web SSH", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22")));
        service = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                network, ConflictDetector.withDefaults(), context, new InMemoryChangeSetRepository(),
                Clock.systemUTC());
        withAgent(null);
    }

    IntentWorkflowService service;

    /** Ağ doğrulamasını verilen ajanla (null: kapalı) kurar (YB-13). */
    void withAgent(AgentClient agent) {
        AuditTrail audit = new AuditTrail(auditLog, Clock.systemUTC());
        VerificationService verification = new VerificationService(service, agent, new InMemoryVerificationStore(),
                Clock.systemUTC());
        mvc = MockMvcBuilders.standaloneSetup(new ChangeSetController(service, audit, verification),
                        new VerificationController(verification, audit), new NetworkController(service))
                .setControllerAdvice(new ApiExceptionHandler(audit)).build();
    }

    /** Oturum açmış kullanıcı adına istek (kimlik doğrulama SecurityConfig'te, burada yalnızca ad). */
    ResultActions postJson(String url, String body, String user) throws Exception {
        return mvc.perform(post(url).principal(new UsernamePasswordAuthenticationToken(user, null, List.of()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Karar uçları: uzman adına. */
    ResultActions postJson(String url, String body) throws Exception {
        return postJson(url, body, "uzman");
    }

    ResultActions submit(String reply) throws Exception {
        llm.enqueue(reply);
        // Gövdedeki ad yok sayılır: niyeti giren oturumdaki kullanıcıdır
        return postJson("/api/intents", "{\"text\":\"Misafirler veritabanına erişemesin\",\"submittedBy\":\"sahte\"}",
                "ayse");
    }

    @Test
    void submitReturnsCreatedChangeSet() throws Exception {
        submit(ADD).andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/change-sets/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.canApprove").value(true))
                .andExpect(jsonPath("$.canReject").value(true))
                .andExpect(jsonPath("$.submittedBy").value("ayse"))
                .andExpect(jsonPath("$.createdAt", startsWith("20")))
                .andExpect(jsonPath("$.changes", hasSize(1)))
                .andExpect(jsonPath("$.changes[0].operation").value("ekle"))
                .andExpect(jsonPath("$.changes[0].action").value("ret"))
                .andExpect(jsonPath("$.changes[0].source.name").value("guest_net"))
                .andExpect(jsonPath("$.changes[0].source.value").value("10.0.3.0/24"))
                .andExpect(jsonPath("$.changes[0].destination.value").value("10.0.2.20/32"))
                .andExpect(jsonPath("$.changes[0].rationale").value("misafir veritabanına erişemez"))
                .andExpect(jsonPath("$.hasBlockingConflict").value(false))
                .andExpect(jsonPath("$.translation.outcome").value("TRANSLATED"))
                .andExpect(jsonPath("$.translation.attempts[0].status").value("OK"))
                .andExpect(jsonPath("$.translation.attempts[0].rawOutput", containsString("guest_net")))
                .andExpect(jsonPath("$.decision").doesNotExist())
                .andExpect(jsonPath("$.impact.headline").value("1 yeni engel."))
                .andExpect(jsonPath("$.impact.lines[0]", startsWith("Engellenir: guest_net (10.0.3.0/24) → ")))
                .andExpect(jsonPath("$.impact.warnings", hasSize(0)));
    }

    @Test
    void approveAppliesAndRejectNeedsReason() throws Exception {
        submit(ADD);
        postJson("/api/change-sets/1/approve", "{\"note\":\"tamam\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.decision.approved").value(true))
                .andExpect(jsonPath("$.decision.actor").value("uzman"))
                .andExpect(jsonPath("$.applyLog[0]", startsWith("eklendi")));
        postJson("/api/change-sets/1/approve", "{}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Bu durumda yapılamaz"))
                .andExpect(jsonPath("$.detail", containsString("APPLIED")));

        submit(BLOCKING).andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.canApprove").value(false))
                .andExpect(jsonPath("$.hasBlockingConflict").value(true))
                .andExpect(jsonPath("$.conflicts[0].severity").value("BLOCKING"));
        postJson("/api/change-sets/2/reject", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail", containsString("gerekçe")));
        postJson("/api/change-sets/2/reject", "{\"note\":\"yönetim erişimini keser\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.decision.note").value("yönetim erişimini keser"));

        mvc.perform(get("/api/change-sets/1/history")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$[1].status").value("APPLYING"))
                .andExpect(jsonPath("$[2].status").value("APPLIED"))
                .andExpect(jsonPath("$[2].actor").value("uzman"));
        mvc.perform(get("/api/change-sets/42/history")).andExpect(status().isNotFound());

        // Denetim kaydı: yalnızca başarılı işlemler, en yeni önce (YB-15)
        List<AuditEvent> events = auditLog.find(new AuditQuery(null, null, null, 50));
        assertThat(events).extracting(AuditEvent::type).containsExactly(AuditEventType.KUME_REDDEDILDI,
                AuditEventType.NIYET_GIRILDI, AuditEventType.KUME_ONAYLANDI, AuditEventType.NIYET_GIRILDI);
        assertThat(events.get(0)).satisfies(e -> {
            assertThat(e.actor()).isEqualTo("uzman");
            assertThat(e.target()).isEqualTo("küme #2");
            assertThat(e.detail()).isEqualTo("sonuç: REJECTED");
        });
        assertThat(events.get(1).detail()).isEqualTo("sonuç: BLOCKED");
        assertThat(events.get(2).detail()).isEqualTo("sonuç: APPLIED");
        assertThat(events.get(3).actor()).isEqualTo("ayse");
        // Serbest metin (niyet, not, gerekçe) kayda kopyalanmaz: içinde gizli bilgi olabilir; metin kümededir
        assertThat(events).allSatisfy(e -> assertThat(e.detail()).doesNotContain("Misafirler", "tamam", "yönetim"));
    }

    @Test
    void approveWithoutBodyAndReviseCreatesANewChangeSet() throws Exception {
        submit(ADD);
        llm.enqueue(ADD);
        postJson("/api/change-sets/1/revise", "{\"note\":\"yalnızca web sunucusu\"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/change-sets/2"))
                .andExpect(jsonPath("$.id").value(2))
                .andExpect(jsonPath("$.revisionOf").value(1))
                .andExpect(jsonPath("$.submittedBy").value("ayse"))
                .andExpect(jsonPath("$.canRevise").value(true));
        mvc.perform(get("/api/change-sets/1")).andExpect(jsonPath("$.status").value("REVISED"))
                .andExpect(jsonPath("$.revisedAs").value(2))
                .andExpect(jsonPath("$.canRevise").value(false))
                .andExpect(jsonPath("$.decision.actor").value("uzman"));
        postJson("/api/change-sets/1/revise", "{\"note\":\"x\"}").andExpect(status().isConflict());
        postJson("/api/change-sets/2/revise", "{}").andExpect(status().isBadRequest());
        mvc.perform(post("/api/change-sets/2/approve").principal(new UsernamePasswordAuthenticationToken("uzman", null,
                List.of()))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPLIED"));
        // Ağ ekranı kuralın hangi kümeden geldiğini gösterir
        mvc.perform(get("/api/network/rules")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].origin.changeSetId").value(2))
                .andExpect(jsonPath("$[0].origin.submittedBy").value("ayse"))
                .andExpect(jsonPath("$[0].origin.approvedBy").value("uzman"))
                .andExpect(jsonPath("$[0].origin.intent").isNotEmpty())
                .andExpect(jsonPath("$[0].origin.appliedAt").isNotEmpty());

        List<AuditEvent> events = auditLog.find(new AuditQuery(null, null, null, 50));
        assertThat(events).extracting(AuditEvent::type).containsExactly(AuditEventType.KUME_ONAYLANDI,
                AuditEventType.DUZELTME_ISTENDI, AuditEventType.NIYET_GIRILDI);
        assertThat(events.get(0).detail()).isEqualTo("sonuç: APPLIED");
        assertThat(events.get(1).target()).isEqualTo("küme #1 → #2");
        assertThat(events.get(1).detail()).isEqualTo("yeni küme: PENDING_APPROVAL");
    }

    @Test
    void anApprovalWhoseResultCannotBeSavedIsStillAudited() throws Exception {
        // Küme ağa uygulanır ama sonucu kaydedilemez: onay gerçekten verildi, denetim kaydına geçmeli
        InMemoryChangeSetRepository inner = new InMemoryChangeSetRepository();
        ChangeSetRepository failing = new ChangeSetRepository() {
            @Override
            public ChangeSet save(ChangeSet cs) {
                if (cs.status() == ChangeSetStatus.APPLIED) {
                    throw new IllegalStateException("disk dolu");
                }
                return inner.save(cs);
            }

            @Override
            public ChangeSet saveRevision(ChangeSet replacement, java.util.function.LongFunction<ChangeSet> closeOld) {
                return inner.saveRevision(replacement, closeOld);
            }

            @Override
            public java.util.Optional<ChangeSet> find(long id) {
                return inner.find(id);
            }

            @Override
            public List<ChangeSet> findAll() {
                return inner.findAll();
            }

            @Override
            public List<ChangeSet> findByStatus(ChangeSetStatus status) {
                return inner.findByStatus(status);
            }

            @Override
            public List<StatusEvent> history(long id) {
                return inner.history(id);
            }
        };
        NetworkContext context = new NetworkContext(
                NetworkContext.load(Path.of("../datasets/envanter.json"), null).inventory(), List.of());
        IntentWorkflowService service = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                network, ConflictDetector.withDefaults(), context, failing, Clock.systemUTC());
        AuditTrail audit = new AuditTrail(auditLog, Clock.systemUTC());
        mvc = MockMvcBuilders.standaloneSetup(new ChangeSetController(service, audit,
                        new VerificationService(service, null, new InMemoryVerificationStore(), Clock.systemUTC())))
                .setControllerAdvice(new ApiExceptionHandler(audit)).build();

        submit(ADD).andExpect(status().isCreated());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> postJson("/api/change-sets/1/approve", "{}"))
                .hasRootCauseMessage("disk dolu");
        AuditEvent approval = auditLog.find(new AuditQuery(AuditEventType.KUME_ONAYLANDI, null, null, 5)).get(0);
        assertThat(approval.target()).isEqualTo("küme #1");
        assertThat(approval.detail()).startsWith("sonuç bilinmiyor").contains("IllegalStateException");

        // Bilinen hatalar (ör. yanlış durum) kayda geçmez: onay verilmedi
        auditLog = new InMemoryAuditLog();
        setUp();
        postJson("/api/change-sets/9/approve", "{}").andExpect(status().isNotFound());
        assertThat(auditLog.find(new AuditQuery(null, null, null, 5))).isEmpty();
    }

    @Test
    void listAndGet() throws Exception {
        submit(ADD);
        submit("{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağ?\"}")
                .andExpect(jsonPath("$.status").value("NEEDS_CLARIFICATION"))
                .andExpect(jsonPath("$.translation.question").value("Hangi ağ?"));

        mvc.perform(get("/api/change-sets")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(2));
        mvc.perform(get("/api/change-sets").param("status", "pending_approval"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(1));
        mvc.perform(get("/api/change-sets").param("status", "uydurma"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("PENDING_APPROVAL")));
        mvc.perform(get("/api/change-sets/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        mvc.perform(get("/api/change-sets/42")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Bulunamadı"));
    }

    @Test
    void badRequests() throws Exception {
        postJson("/api/intents", "{\"text\":\"\"}", "ayse").andExpect(status().isBadRequest());
        postJson("/api/intents", "{bozuk", "ayse").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("UTF-8")));
        mvc.perform(post("/api/intents")).andExpect(status().is4xxClientError());
    }

    @Test
    void controllerErrorsMapToGatewayStatuses() throws Exception {
        network.failure = new ControllerException("Bağlantı reddedildi", null, false, null);
        submit(ADD).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail", containsString("çakışma denetimi yapılamaz")));
        network.failure = new ControllerException("HTTP 500", null, true, null);
        mvc.perform(get("/api/network/rules")).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Denetleyici hatası"));
    }

    @Test
    void networkEndpoints() throws Exception {
        network.addRule(AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443"));
        mvc.perform(get("/api/network/rules")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].controllerId").value("0000000000000001/2"))
                .andExpect(jsonPath("$[0].source.name").value("guest_net"))
                .andExpect(jsonPath("$[0].destination.name").value("web_server"))
                .andExpect(jsonPath("$[0].port.name").value("https"))
                .andExpect(jsonPath("$[0].port.value").value("443"))
                .andExpect(jsonPath("$[0].origin").value(nullValue())); // IntentACL dışından konmuş
        mvc.perform(get("/api/network/inventory")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("guest_net"))
                .andExpect(jsonPath("$[0].type").value("alt_ag"));
        mvc.perform(get("/api/network/protected-flows")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Yönetimden web SSH"))
                .andExpect(jsonPath("$[0].port").value("22"));
    }

    @Test
    void removalEndpointCreatesAnLlmFreeChangeSetAndIsAudited() throws Exception {
        network.addRule(AclRule.of("x", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp", "443"));
        postJson("/api/change-sets/removal", "{\"controllerId\":\"0000000000000001/2\",\"reason\":\"HTTPS açılacak\"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/change-sets/1"))
                .andExpect(jsonPath("$.intent").value("Ağdaki kuralı kaldır: guest_net → web_server tcp/https (ret, öncelik 1000)"))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.canRevise").value(false))
                .andExpect(jsonPath("$.changes[0].operation").value("sil"));
        assertThat(llm.received()).isEmpty();
        postJson("/api/change-sets/removal", "{\"controllerId\":\"0000000000000001/99\",\"reason\":\"x\"}")
                .andExpect(status().isBadRequest());
        postJson("/api/change-sets/removal", "{\"controllerId\":\"0000000000000001/2\"}")
                .andExpect(status().isBadRequest());
        assertThat(auditLog.find(new AuditQuery(null, null, null, 50))).extracting(AuditEvent::type)
                .contains(AuditEventType.KALDIRMA_ISTENDI);
    }

    /** guest1 ve web hostları; erişilebilir denemeler {@code open} kümesinde. */
    static final class Agent implements AgentClient {
        final java.util.Set<String> open = new java.util.HashSet<>();
        boolean down;

        @Override
        public List<AgentHost> hosts() {
            if (down) {
                throw new VerificationException.AgentUnavailable("bağlantı reddedildi", null);
            }
            return List.of(new AgentHost("guest1", "10.0.3.15"), new AgentHost("web", "10.0.1.10"));
        }

        @Override
        public ProbeResult probe(String source, String destination, Protocol protocol, Integer port) {
            return new ProbeResult(open.contains(source + ">" + destination + ":" + protocol.irValue()), "sahte", 3);
        }
    }

    static final String GUEST_WEB_PING = "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":1000,\"eylem\":\"ret\","
            + "\"kaynak\":\"guest_net\",\"hedef\":\"web_server\",\"protokol\":\"icmp\",\"hedef_port\":\"any\","
            + "\"gerekce\":\"deneme\"}]}";

    @Test
    void approvedChangeSetIsVerifiedAndCanBeReverted() throws Exception {
        Agent agent = new Agent();
        withAgent(agent);
        agent.open.add("guest1>10.0.1.10:icmp"); // kural ağda etkisiz
        submit(GUEST_WEB_PING);
        postJson("/api/change-sets/1/approve", "{}").andExpect(jsonPath("$.status").value("APPLIED"));
        mvc.perform(get("/api/change-sets/1/verification")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.run").value(1))
                .andExpect(jsonPath("$.failed").value(true))
                .andExpect(jsonPath("$.counts.UYUMSUZ").value(1))
                .andExpect(jsonPath("$.results[0].expected").value("ERISIM_YOK"))
                .andExpect(jsonPath("$.results[0].observed").value(true));

        agent.open.clear();
        postJson("/api/change-sets/1/verify", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.run").value(2))
                .andExpect(jsonPath("$.failed").value(false))
                .andExpect(jsonPath("$.results[0].verdict").value("UYUMLU"));

        postJson("/api/change-sets/1/revert", "{}").andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/change-sets/2"))
                .andExpect(jsonPath("$.intent").value("#1 kümesini geri al"))
                .andExpect(jsonPath("$.revertOf").value(1))
                .andExpect(jsonPath("$.canRevise").value(false))
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"))
                .andExpect(jsonPath("$.changes[0].operation").value("sil"));
        postJson("/api/change-sets/2/verify", "{}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Bu durumda doğrulanamaz"));

        agent.down = true;
        postJson("/api/change-sets/2/approve", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED")); // doğrulanamasa da onay geçerli
        postJson("/api/change-sets/2/verify", "{}").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Doğrulama ajanına ulaşılamadı"));
        mvc.perform(get("/api/change-sets/2/verification")).andExpect(jsonPath("$.results", hasSize(0)))
                .andExpect(jsonPath("$.run").value(nullValue()));

        List<AuditEvent> events = auditLog.find(new AuditQuery(null, null, null, 50));
        assertThat(events).extracting(AuditEvent::type).containsSubsequence(AuditEventType.DOGRULAMA_YAPILDI,
                AuditEventType.KUME_ONAYLANDI, AuditEventType.GERI_ALMA_ISTENDI, AuditEventType.DOGRULAMA_YAPILDI,
                AuditEventType.DOGRULAMA_YAPILDI, AuditEventType.KUME_ONAYLANDI);
        assertThat(events.get(0).detail()).startsWith("doğrulama yapılamadı");
        assertThat(events).filteredOn(e -> e.type() == AuditEventType.GERI_ALMA_ISTENDI).singleElement()
                .satisfies(e -> assertThat(e.target()).isEqualTo("küme #1 → #2"));
        assertThat(events).filteredOn(e -> e.type() == AuditEventType.DOGRULAMA_YAPILDI)
                .extracting(AuditEvent::detail).contains("doğrulama 1: UYUMSUZ 1", "doğrulama 2: UYUMLU 1");
    }

    @Test
    void verificationIsOffWithoutAnAgent() throws Exception {
        submit(GUEST_WEB_PING);
        postJson("/api/change-sets/1/approve", "{}").andExpect(jsonPath("$.status").value("APPLIED"));
        mvc.perform(get("/api/change-sets/1/verification")).andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.failed").value(false));
        postJson("/api/change-sets/1/verify", "{}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Ağ doğrulaması kapalı"));
    }
}

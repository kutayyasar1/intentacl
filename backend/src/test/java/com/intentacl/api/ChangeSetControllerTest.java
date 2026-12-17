package com.intentacl.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.adapter.ControllerException;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.context.NetworkContext;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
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
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        NetworkContext context = new NetworkContext(
                NetworkContext.load(Path.of("../datasets/envanter.json"), null).inventory(),
                List.of(ProtectedFlow.of("k1", "Yönetimden web SSH", "10.0.9.0/24", "10.0.1.10/32", "tcp", "22")));
        IntentWorkflowService service = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                network, ConflictDetector.withDefaults(), context, new InMemoryChangeSetRepository(),
                Clock.systemUTC());
        mvc = MockMvcBuilders.standaloneSetup(new ChangeSetController(service), new NetworkController(service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    ResultActions postJson(String url, String body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    ResultActions submit(String reply) throws Exception {
        llm.enqueue(reply);
        return postJson("/api/intents", "{\"text\":\"Misafirler veritabanına erişemesin\",\"submittedBy\":\"ayse\"}");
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
                .andExpect(jsonPath("$.decision").doesNotExist());
    }

    @Test
    void approveAppliesAndRejectNeedsReason() throws Exception {
        submit(ADD);
        postJson("/api/change-sets/1/approve", "{\"actor\":\"uzman\",\"note\":\"tamam\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.decision.approved").value(true))
                .andExpect(jsonPath("$.decision.actor").value("uzman"))
                .andExpect(jsonPath("$.applyLog[0]", startsWith("eklendi")));
        postJson("/api/change-sets/1/approve", "{\"actor\":\"uzman\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Bu durumda yapılamaz"))
                .andExpect(jsonPath("$.detail", containsString("APPLIED")));

        submit(BLOCKING).andExpect(jsonPath("$.status").value("BLOCKED"))
                .andExpect(jsonPath("$.canApprove").value(false))
                .andExpect(jsonPath("$.hasBlockingConflict").value(true))
                .andExpect(jsonPath("$.conflicts[0].severity").value("BLOCKING"));
        postJson("/api/change-sets/2/reject", "{\"actor\":\"uzman\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail", containsString("gerekçe")));
        postJson("/api/change-sets/2/reject", "{\"actor\":\"uzman\",\"note\":\"yönetim erişimini keser\"}")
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
        postJson("/api/intents", "{\"text\":\"\",\"submittedBy\":\"ayse\"}").andExpect(status().isBadRequest());
        postJson("/api/intents", "{bozuk").andExpect(status().isBadRequest())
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
                .andExpect(jsonPath("$[0].port.value").value("443"));
        mvc.perform(get("/api/network/inventory")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("guest_net"))
                .andExpect(jsonPath("$[0].type").value("alt_ag"));
        mvc.perform(get("/api/network/protected-flows")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Yönetimden web SSH"))
                .andExpect(jsonPath("$[0].port").value("22"));
    }
}

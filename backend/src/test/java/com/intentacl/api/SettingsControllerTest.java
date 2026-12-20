package com.intentacl.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.adapter.RyuProperties;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditQuery;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.context.InventoryService;
import com.intentacl.llm.InMemoryLlmSettingsRepository;
import com.intentacl.llm.LlmException;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.llm.LlmRequest;
import com.intentacl.llm.LlmResponse;
import com.intentacl.llm.LlmSettingsService;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.FakeController;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Ayarlar ucu (UI-10). Rol denetimi güvenlik testinde. */
class SettingsControllerTest {

    /** Model listesi veren ya da vermeyen sahte sağlayıcı. */
    record ListingProvider(String model, List<String> models) implements LlmProvider {
        @Override
        public String name() {
            return "sahte";
        }

        @Override
        public LlmResponse complete(LlmRequest request) {
            throw LlmException.unreachable("kullanılmaz", null);
        }

        @Override
        public List<String> availableModels() {
            if (models == null) {
                throw LlmException.unreachable("ollama sağlayıcısına ulaşılamıyor", null);
            }
            return models;
        }
    }

    final InMemoryAuditLog auditLog = new InMemoryAuditLog();
    TranslationService translation;
    MockMvc mvc;
    List<String> models = List.of("llama3.1:8b", "qwen2.5:7b-instruct");

    @BeforeEach
    void setUp() {
        translation = new TranslationService(LlmProvider.scripted(), LlmProperties.DEFAULTS);
        LlmSettingsService settings = new LlmSettingsService(LlmProperties.DEFAULTS, new InMemoryLlmSettingsRepository(),
                p -> new ListingProvider(p.model(), models), translation::reconfigure, Clock.systemUTC());
        InventoryService inventory = InventoryService.fromFiles(Path.of("../datasets/envanter.json"), null);
        IntentWorkflowService workflow = new IntentWorkflowService(translation, new FakeController("s1"),
                ConflictDetector.withDefaults(), inventory, new InMemoryChangeSetRepository(), Clock.systemUTC(), true);
        AuditTrail audit = new AuditTrail(auditLog, Clock.systemUTC());
        mvc = MockMvcBuilders.standaloneSetup(new SettingsController(settings,
                        new RyuProperties("http://localhost:8080", "all", Duration.ofSeconds(10)), workflow, audit))
                .setControllerAdvice(new ApiExceptionHandler(audit)).build();
    }

    ResultActions save(String body) throws Exception {
        Principal admin = () -> "yonetici";
        return mvc.perform(put("/api/settings/llm").principal(admin).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void showsTheCurrentSettings() throws Exception {
        mvc.perform(get("/api/settings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.llm.provider").value("ollama"))
                .andExpect(jsonPath("$.llm.baseUrl").value("http://localhost:11434"))
                .andExpect(jsonPath("$.llm.model").value("qwen2.5:7b-instruct"))
                .andExpect(jsonPath("$.llm.timeoutSeconds").value(60))
                .andExpect(jsonPath("$.llm.promptVersion").isNotEmpty())
                .andExpect(jsonPath("$.llm.version").value(0))
                .andExpect(jsonPath("$.llm.actor").value(nullValue()))
                .andExpect(jsonPath("$.ryu.baseUrl").value("http://localhost:8080"))
                .andExpect(jsonPath("$.ryu.switchId").value("all"))
                .andExpect(jsonPath("$.separationOfDuties").value(true));
        mvc.perform(get("/api/settings/llm/models")).andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("ollama"))
                .andExpect(jsonPath("$.models[0]").value("llama3.1:8b"));
    }

    @Test
    void anAdminSwitchesTheModelAndTheNextTranslationUsesIt() throws Exception {
        save("{\"baseVersion\":0,\"model\":\"llama3.1:8b\",\"temperature\":0.1,\"maxRetries\":1,\"timeoutSeconds\":120}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.model").value("llama3.1:8b")).andExpect(jsonPath("$.actor").value("yonetici"));
        assertThat(translation.provider().model()).isEqualTo("llama3.1:8b");
        assertThat(translation.properties().maxRetries()).isEqualTo(1);
        assertThat(auditLog.find(new AuditQuery(AuditEventType.AYARLAR_DEGISTI, null, null, 5))).singleElement()
                .satisfies(e -> {
                    assertThat(e.target()).isEqualTo("model ayarları sürüm #1");
                    assertThat(e.detail()).startsWith("model: qwen2.5:7b-instruct → llama3.1:8b; sıcaklık: 0.0 → 0.1");
                });

        save("{\"baseVersion\":0,\"model\":\"x\",\"temperature\":0,\"maxRetries\":1,\"timeoutSeconds\":60}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Ayarlar değişti"));
        save("{\"baseVersion\":1,\"model\":\"kötü model\",\"temperature\":0,\"maxRetries\":1,\"timeoutSeconds\":60}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.title").value("Geçersiz ayar"));
        save("{\"baseVersion\":1,\"model\":\"x\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("timeoutSeconds")));
    }

    @Test
    void secretsInAddressesAreHidden() {
        assertThat(SettingsController.redact("http://localhost:11434")).isEqualTo("http://localhost:11434");
        assertThat(SettingsController.redact("https://kullanici:parola@api.example.com:8443/v1?key=gizli"))
                .isEqualTo("https://***@api.example.com:8443/v1?***");
        assertThat(SettingsController.redact("localhost:8080")).isEqualTo("(gösterilemiyor)");
        assertThat(SettingsController.redact("http://a b")).isEqualTo("(gösterilemiyor)");
    }

    @Test
    void anUnreachableProviderGivesBadGateway() throws Exception {
        models = null;
        setUp();
        mvc.perform(get("/api/settings/llm/models")).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Model listesi alınamadı"))
                .andExpect(jsonPath("$.detail").value(containsString("ulaşılamıyor")));
    }
}

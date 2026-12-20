package com.intentacl.api;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerCallLog;
import com.intentacl.adapter.InMemoryControllerCallStore;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import com.intentacl.conflict.ConflictDetector;
import com.intentacl.context.InventoryService;
import com.intentacl.llm.LlmProperties;
import com.intentacl.llm.LlmProvider;
import com.intentacl.translation.TranslationService;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.FakeController;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import com.intentacl.workflow.IntentWorkflowService;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Denetleyici çağrı kaydı ucu (FR-41). Rol denetimi güvenlik testinde. */
class ControllerCallControllerTest {

    @Test
    void callsAreListedPerChangeSetAndPaged() throws Exception {
        InMemoryControllerCallStore store = new InMemoryControllerCallStore();
        LlmProvider.Scripted llm = LlmProvider.scripted();
        IntentWorkflowService workflow = new IntentWorkflowService(new TranslationService(llm, LlmProperties.DEFAULTS),
                new FakeController("s1"), ConflictDetector.withDefaults(),
                InventoryService.fromFiles(Path.of("../datasets/envanter.json"), null),
                new InMemoryChangeSetRepository(), Clock.systemUTC(), true);
        llm.enqueue("{\"durum\":\"belirsiz\",\"soru\":\"Hangi ağ?\"}");
        ChangeSet cs = workflow.submit("deneme", "ayse");
        Instant t = Instant.parse("2026-12-20T10:00:00Z");
        store.record(new ControllerCall("ryu", "all", "PUT", "/firewall/module/enable/all", "", 200, "ok", true, "", 2, t));
        try (ControllerCallLog.Scope ignored = ControllerCallLog.changeSet(cs.id())) {
            store.record(new ControllerCall("ryu", "s1", "POST", "/firewall/rules/s1", "{\"a\":1}", 200,
                    "y".repeat(1500), true, "", 5, t));
        }
        AuditTrail audit = new AuditTrail(new InMemoryAuditLog(), Clock.systemUTC());
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerCallController(store, workflow))
                .setControllerAdvice(new ApiExceptionHandler(audit)).build();

        mvc.perform(get("/api/change-sets/" + cs.id() + "/controller-calls")).andExpect(status().isOk())
                .andExpect(jsonPath("$.calls", hasSize(1))).andExpect(jsonPath("$.calls[0].method").value("POST"))
                .andExpect(jsonPath("$.calls[0].changeSetId").value(cs.id()))
                .andExpect(jsonPath("$.calls[0].request").value("{\"a\":1}"))
                .andExpect(jsonPath("$.calls[0].response").value("y".repeat(1000) + "…"))
                .andExpect(jsonPath("$.next").value(nullValue()));
        mvc.perform(get("/api/change-sets/99/controller-calls")).andExpect(status().isNotFound());
        mvc.perform(get("/api/controller-calls")).andExpect(status().isOk())
                .andExpect(jsonPath("$.calls", hasSize(2))).andExpect(jsonPath("$.next").value(nullValue()));
        mvc.perform(get("/api/controller-calls?limit=1")).andExpect(jsonPath("$.calls[0].id").value(2))
                .andExpect(jsonPath("$.next").value(2));
        // Tam sınırda kalan son sayfa "sonraki sayfa var" demez
        mvc.perform(get("/api/controller-calls?limit=0&before=2")).andExpect(jsonPath("$.calls[0].id").value(1))
                .andExpect(jsonPath("$.calls[0].changeSetId").value(nullValue()))
                .andExpect(jsonPath("$.next").value(nullValue()));
        mvc.perform(get("/api/controller-calls?limit=2")).andExpect(jsonPath("$.calls", hasSize(2)))
                .andExpect(jsonPath("$.next").value(nullValue()));
    }
}

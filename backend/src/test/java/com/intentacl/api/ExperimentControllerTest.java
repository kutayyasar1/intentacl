package com.intentacl.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditQuery;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import com.intentacl.experiment.ExperimentService;
import com.intentacl.experiment.ExperimentServiceTest;
import com.intentacl.experiment.TranslationCaseFiles;
import com.intentacl.llm.LlmProperties;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Clock;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Deney ucu (UI-11). Rol denetimi güvenlik testinde. */
class ExperimentControllerTest {

    @TempDir
    Path reports;

    final InMemoryAuditLog auditLog = new InMemoryAuditLog();
    final CountDownLatch gate = new CountDownLatch(1);
    ExperimentService experiments;
    MockMvc mvc;

    MockMvc mvc(Path dataDir) {
        experiments = new ExperimentService(dataDir, reports, () -> LlmProperties.DEFAULTS,
                p -> ExperimentServiceTest.fake(p.model(), gate), Clock.systemUTC());
        AuditTrail audit = new AuditTrail(auditLog, Clock.systemUTC());
        mvc = MockMvcBuilders.standaloneSetup(new ExperimentController(experiments, audit))
                .setControllerAdvice(new ApiExceptionHandler(audit)).build();
        return mvc;
    }

    @AfterEach
    void close() {
        gate.countDown();
        experiments.close();
    }

    @Test
    void anAdminStartsWatchesStopsAndDownloadsARun() throws Exception {
        mvc(TranslationCaseFiles.dataDirectory());
        Principal admin = () -> "yonetici";
        mvc.perform(get("/api/experiments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.dataset.cases").value(100)).andExpect(jsonPath("$.dataset.intents").value(200))
                .andExpect(jsonPath("$.datasetError").value(nullValue())).andExpect(jsonPath("$.runs").isEmpty());
        mvc.perform(post("/api/experiments").principal(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"model\":\"llama3.1:8b\",\"limit\":2}"))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("CALISIYOR")).andExpect(jsonPath("$.total").value(4));
        mvc.perform(post("/api/experiments").principal(admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Deney çalışıyor"));
        mvc.perform(post("/api/experiments/1/cancel").principal(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelRequested").value(true));
        gate.countDown();
        ExperimentServiceTest.await(experiments, 1);
        mvc.perform(get("/api/experiments/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DURDURULDU")).andExpect(jsonPath("$.done").value(1))
                .andExpect(jsonPath("$.patterns[0].total").value(1)).andExpect(jsonPath("$.outcomes").isMap())
                .andExpect(jsonPath("$.reportFolder").value(containsString("deney-1-")))
                .andExpect(jsonPath("$.reportError").value(nullValue()));
        mvc.perform(get("/api/experiments")).andExpect(jsonPath("$.runs[0].id").value(1))
                .andExpect(jsonPath("$.runs[0].patterns").value(nullValue()));
        mvc.perform(get("/api/experiments/1/csv")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", containsString("ceviri-deneyi-1-llama3.1_8b.csv")))
                .andExpect(content().string(containsString("cumle_id;vaka_id")));
        // Bitmiş deneyi durdurmak denetim kaydına girmez
        mvc.perform(post("/api/experiments/1/cancel").principal(admin)).andExpect(status().isOk());
        assertThat(auditLog.find(new AuditQuery(null, null, null, 10)))
                .extracting(e -> e.type()).containsExactlyInAnyOrder(AuditEventType.DENEY_BASLATILDI,
                        AuditEventType.DENEY_DURDURULDU);
        mvc.perform(get("/api/experiments/7")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Deney bulunamadı"));
        mvc.perform(post("/api/experiments").principal(admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"limit\":0}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Deney başlatılamadı"));
    }

    @Test
    void aMissingDatasetIsReported() throws Exception {
        mvc(reports);
        mvc.perform(get("/api/experiments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.dataset").value(nullValue()))
                .andExpect(jsonPath("$.datasetError").value(containsString("Test kümesi okunamadı")));
        Principal admin = () -> "yonetici";
        mvc.perform(post("/api/experiments").principal(admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.title").value("Test kümesi okunamadı"));
    }
}

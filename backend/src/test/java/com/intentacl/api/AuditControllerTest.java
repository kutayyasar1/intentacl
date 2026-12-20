package com.intentacl.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.audit.InMemoryAuditLog;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Denetim kaydı ucu (YB-15, UI-09): süzme, sayfalama, hatalı istekler. Rol denetimi güvenlik testinde. */
class AuditControllerTest {

    final AuditTrail trail = new AuditTrail(new InMemoryAuditLog(),
            Clock.fixed(Instant.parse("2026-12-20T09:00:00Z"), ZoneOffset.UTC));
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AuditController(trail))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        for (int i = 1; i <= 5; i++) {
            trail.record(i <= 3 ? "ayse" : "uzman", "10.0.0." + i, i == 5 ? AuditEventType.YETKISIZ_ISTEK
                    : AuditEventType.OTURUM_ACILDI, "hedef " + i, "ayrıntı " + i);
        }
    }

    @Test
    void newestFirstWithLabels() throws Exception {
        mvc.perform(get("/api/audit")).andExpect(status().isOk())
                .andExpect(jsonPath("$.events", hasSize(5)))
                .andExpect(jsonPath("$.next").value(nullValue()))
                .andExpect(jsonPath("$.events[0].id").value(5))
                .andExpect(jsonPath("$.events[0].actor").value("uzman"))
                .andExpect(jsonPath("$.events[0].address").value("10.0.0.5"))
                .andExpect(jsonPath("$.events[0].type").value("YETKISIZ_ISTEK"))
                .andExpect(jsonPath("$.events[0].typeLabel").value("Yetkisiz istek"))
                .andExpect(jsonPath("$.events[0].target").value("hedef 5"))
                .andExpect(jsonPath("$.events[0].detail").value("ayrıntı 5"))
                .andExpect(jsonPath("$.events[0].at").value("2026-12-20T09:00:00Z"));
    }

    @Test
    void pagesThroughOlderEvents() throws Exception {
        mvc.perform(get("/api/audit").param("limit", "2"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(5, 4)))
                .andExpect(jsonPath("$.next").value(4));
        mvc.perform(get("/api/audit").param("limit", "2").param("before", "4"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(3, 2)))
                .andExpect(jsonPath("$.next").value(2));
        mvc.perform(get("/api/audit").param("limit", "2").param("before", "2"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(1)))
                .andExpect(jsonPath("$.next").value(nullValue()));
    }

    @Test
    void pagingKeepsTheFilterAndWorksOneByOne() throws Exception {
        mvc.perform(get("/api/audit").param("actor", "ayse").param("limit", "2"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(3, 2)))
                .andExpect(jsonPath("$.next").value(2));
        mvc.perform(get("/api/audit").param("actor", "ayse").param("limit", "2").param("before", "2"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(1)))
                .andExpect(jsonPath("$.next").value(nullValue()));
        mvc.perform(get("/api/audit").param("limit", "1"))
                .andExpect(jsonPath("$.events[*].id").value(org.hamcrest.Matchers.contains(5)))
                .andExpect(jsonPath("$.next").value(5));
        // Tam sayfa: tam olarak "limit" kadar kayıt kaldıysa sonraki sayfa yoktur
        mvc.perform(get("/api/audit").param("limit", "5")).andExpect(jsonPath("$.events", hasSize(5)))
                .andExpect(jsonPath("$.next").value(nullValue()));
    }

    @Test
    void filtersByTypeAndActor() throws Exception {
        mvc.perform(get("/api/audit").param("type", " yetkisiz_istek ")).andExpect(jsonPath("$.events", hasSize(1)));
        mvc.perform(get("/api/audit").param("actor", " ayse ")).andExpect(jsonPath("$.events", hasSize(3)));
        mvc.perform(get("/api/audit").param("type", "OTURUM_ACILDI").param("actor", "uzman"))
                .andExpect(jsonPath("$.events", hasSize(1))).andExpect(jsonPath("$.events[0].id").value(4));
        mvc.perform(get("/api/audit").param("type", "").param("actor", "")).andExpect(jsonPath("$.events", hasSize(5)));
    }

    @Test
    void badParametersAreRejected() throws Exception {
        mvc.perform(get("/api/audit").param("type", "YOK")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Geçersiz olay türü")));
        mvc.perform(get("/api/audit").param("limit", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/audit").param("limit", "501")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/audit").param("limit", "500")).andExpect(status().isOk());
    }

    @Test
    void typesAreListedWithTurkishLabels() throws Exception {
        mvc.perform(get("/api/audit/types")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(AuditEventType.values().length)))
                .andExpect(jsonPath("$[0].name").value("OTURUM_ACILDI"))
                .andExpect(jsonPath("$[0].label").value("Oturum açıldı"));
    }
}

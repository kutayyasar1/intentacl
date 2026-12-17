package com.intentacl.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.persistence.JdbcChangeSetRepository;
import com.intentacl.persistence.TestDatabases;
import com.intentacl.workflow.InMemoryChangeSetRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Yönetim uçları: tek çağrıyla yedek (SRS DB-06). */
class AdminControllerTest {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T10:00:00.123Z"), ZoneOffset.UTC);

    MockMvc mvc(AdminController controller) {
        return MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void backupWritesATimestampedCopy(@TempDir Path dir) throws Exception {
        JdbcChangeSetRepository repo = new JdbcChangeSetRepository(TestDatabases.fresh());
        MockMvc mvc = mvc(new AdminController(repo, dir.resolve("yedekler"), CLOCK));

        mvc.perform(post("/api/admin/backup")).andExpect(status().isOk())
                .andExpect(jsonPath("$.file", endsWith("intentacl-20261217-100000-123.db")))
                .andExpect(jsonPath("$.bytes", greaterThan(0)))
                .andExpect(jsonPath("$.at").value("2026-12-17T10:00:00.123Z"));
        // Aynı anda ikinci yedek var olan dosyanın üzerine yazmaz
        mvc.perform(post("/api/admin/backup")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("zaten var")));
    }

    @Test
    void memoryStoreHasNothingToBackUp(@TempDir Path dir) throws Exception {
        mvc(new AdminController(new InMemoryChangeSetRepository(), dir, CLOCK))
                .perform(post("/api/admin/backup")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("memory")));
    }
}

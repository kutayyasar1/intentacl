package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.llm.LlmSettingsException;
import com.intentacl.llm.LlmSettingsVersion;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Model ayarı sürümlerinin veritabanında saklanması (UI-10). */
class JdbcLlmSettingsRepositoryTest {

    final DataSource db = TestDatabases.fresh();
    final JdbcLlmSettingsRepository repository = new JdbcLlmSettingsRepository(db);

    static LlmSettingsVersion v(String model) {
        return new LlmSettingsVersion(0, Instant.parse("2026-12-20T10:00:00Z"), "yonetici", "ollama", model, 0.2, 1, 90);
    }

    @Test
    void versionsAreAppendedAtomicallyAndCannotChange() {
        assertThat(repository.latest()).isEmpty();
        LlmSettingsVersion first = repository.append(v("llama3.1:8b"), 0);
        assertThat(first.id()).isEqualTo(1);
        assertThat(repository.latest()).contains(first);
        assertThatThrownBy(() -> repository.append(v("x"), 0)).isInstanceOf(LlmSettingsException.Conflict.class);
        assertThatThrownBy(() -> repository.append(first, 1)).isInstanceOf(IllegalArgumentException.class);

        JdbcClient jdbc = JdbcClient.create(db);
        assertThatThrownBy(() -> jdbc.sql("UPDATE llm_ayari SET model = 'x'").update()).hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM llm_ayari").update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO llm_ayari (zaman, yapan, saglayici, model, sicaklik, "
                + "yeniden_deneme, zaman_asimi_sn) VALUES ('z', 'y', 'ollama', 'm', 3, 0, 1)").update())
                .hasMessageContaining("CHECK");
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO llm_ayari (zaman, yapan, saglayici, model, sicaklik, "
                + "yeniden_deneme, zaman_asimi_sn) VALUES ('z', 'y', 'baska', 'm', 0, 0, 1)").update())
                .hasMessageContaining("CHECK");
        assertThat(repository.latest()).contains(first);
    }
}

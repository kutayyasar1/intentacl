package com.intentacl.persistence;

import com.intentacl.llm.LlmSettingsException;
import com.intentacl.llm.LlmSettingsRepository;
import com.intentacl.llm.LlmSettingsVersion;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Model ayarı sürümlerini {@code llm_ayari} tablosunda saklayan depo (UI-10, SQLite). Yalnızca eklenebilir. */
public final class JdbcLlmSettingsRepository implements LlmSettingsRepository {

    private final JdbcClient jdbc;

    public JdbcLlmSettingsRepository(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public Optional<LlmSettingsVersion> latest() {
        return jdbc.sql("SELECT * FROM llm_ayari ORDER BY id DESC LIMIT 1").query(JdbcLlmSettingsRepository::read)
                .optional();
    }

    @Override
    public LlmSettingsVersion append(LlmSettingsVersion v, long expectedLatest) {
        if (v.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş sürüm yeniden eklenemez: #" + v.id());
        }
        // Denetim ve ekleme tek SQL cümlesi: aynı veritabanını kullanan başka bir uygulama araya giremez
        Optional<Long> id = jdbc.sql("INSERT INTO llm_ayari (zaman, yapan, saglayici, model, sicaklik, "
                        + "yeniden_deneme, zaman_asimi_sn) SELECT ?, ?, ?, ?, ?, ?, ? "
                        + "WHERE coalesce((SELECT max(id) FROM llm_ayari), 0) = ? RETURNING id")
                .params(v.at().toString(), v.actor(), v.provider(), v.model(), v.temperature(), v.maxRetries(), v.timeoutSeconds(),
                        expectedLatest)
                .query(Long.class).optional();
        return v.withId(id.orElseThrow(() -> new LlmSettingsException.Conflict(
                "Ayarlar başka bir yerden değiştirildi (beklenen sürüm #" + expectedLatest + "). Sayfayı yenileyin.")));
    }

    private static LlmSettingsVersion read(ResultSet rs, int rowNum) throws SQLException {
        return new LlmSettingsVersion(rs.getLong("id"), Instant.parse(rs.getString("zaman")), rs.getString("yapan"),
                rs.getString("saglayici"), rs.getString("model"), rs.getDouble("sicaklik"), rs.getInt("yeniden_deneme"),
                rs.getInt("zaman_asimi_sn"));
    }
}

package com.intentacl.persistence;

import com.intentacl.context.InventoryException;
import com.intentacl.context.InventoryVersion;
import com.intentacl.context.InventoryVersionRepository;
import com.intentacl.context.NetworkContext;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Envanter sürümlerini {@code envanter_surumu} tablosunda saklayan depo (UI-08, SQLite). Gövde envanter
 * dosyasıyla aynı JSON biçimindedir. Tablo yalnızca eklenebilir (SRS DB-05).
 */
public final class JdbcInventoryVersionRepository implements InventoryVersionRepository {

    private final JdbcClient jdbc;

    public JdbcInventoryVersionRepository(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        SqliteDatabase.prepare(dataSource);
    }

    @Override
    public Optional<InventoryVersion> latest() {
        return jdbc.sql("SELECT * FROM envanter_surumu ORDER BY id DESC LIMIT 1")
                .query(JdbcInventoryVersionRepository::read).optional();
    }

    @Override
    public InventoryVersion append(InventoryVersion v, long expectedLatest) {
        if (v.id() != 0) {
            throw new IllegalArgumentException("Kaydedilmiş sürüm yeniden eklenemez: #" + v.id());
        }
        // Denetim ve ekleme tek SQL cümlesi: aynı veritabanını kullanan başka bir uygulama araya giremez
        Optional<Long> id = jdbc.sql("INSERT INTO envanter_surumu (zaman, yapan, ozet, govde) "
                        + "SELECT ?, ?, ?, ? WHERE coalesce((SELECT max(id) FROM envanter_surumu), 0) = ? RETURNING id")
                .params(v.at().toString(), v.actor(), v.summary(), NetworkContext.inventoryJson(v.objects()),
                        expectedLatest)
                .query(Long.class).optional();
        return v.withId(id.orElseThrow(() -> new InventoryException.Conflict(
                "Envanter başka bir yerden değiştirildi (beklenen sürüm #" + expectedLatest + "). Sayfayı yenileyin; "
                        + "sürmezse uygulamayı yeniden başlatın.")));
    }

    private static InventoryVersion read(ResultSet rs, int rowNum) throws SQLException {
        long id = rs.getLong("id");
        return new InventoryVersion(id, Instant.parse(rs.getString("zaman")), rs.getString("yapan"),
                rs.getString("ozet"),
                NetworkContext.parseInventory(rs.getString("govde"), "envanter sürümü #" + id).objects());
    }
}

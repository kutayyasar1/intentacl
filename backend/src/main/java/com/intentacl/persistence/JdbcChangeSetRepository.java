package com.intentacl.persistence;

import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.StatusEvent;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Değişiklik kümelerini veritabanında saklayan depo (YB-17, SDD TK-08).
 *
 * <p>Her küme {@code degisiklik_kumesi} tablosunda bir satırdır. Sorgulanan alanlar (durum, giren,
 * zamanlar, niyet) ayrı sütunlardadır; kümenin tamamı (çeviri denemeleri, aday kurallar, çakışma
 * raporu, karar, uygulama kaydı) {@code govde} sütununda JSON olarak durur. Kümenin iç yapısı
 * değiştikçe tabloyu değiştirmek gerekmesin diye böyle seçildi; {@code bicim_surumu} sütunu eski
 * satırların yanlış okunmasını önler.
 *
 * <p>{@code durum_gecmisi} tablosu denetim izidir: küme ilk kaydedildiğinde ve durumu her değiştiğinde
 * bir satır eklenir; satırlar güncellenmez ve silinmez (SRS DB-05). Küme ve geçmiş satırı aynı
 * veritabanı işleminde (transaction) yazılır.
 *
 * <p>Şema, açılışta Flyway göçleriyle kurulur ya da güncellenir ({@code db/migration}, SRS DB-04).
 */
public final class JdbcChangeSetRepository implements ChangeSetRepository {

    /** {@code body} sütunundaki JSON'un biçim sürümü. */
    static final int FORMAT_VERSION = 1;

    /** Şema göçlerinin yeri (SRS DB-04). */
    static final String MIGRATIONS = "classpath:db/migration";

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper json = JsonMapper.builder()
            // Kayıtlardaki hesaplanan alanlar (ör. AclRule.isDefaultPolicy) JSON'a yazılır ama okunurken
            // karşılığı yoktur.
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public JdbcChangeSetRepository(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "dataSource");
        this.jdbc = JdbcClient.create(dataSource);
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        Flyway.configure().dataSource(dataSource).locations(MIGRATIONS).load().migrate();
    }

    @Override
    public ChangeSet save(ChangeSet changeSet) {
        Objects.requireNonNull(changeSet, "changeSet");
        return tx.execute(status -> changeSet.id() == 0 ? insert(changeSet) : update(changeSet));
    }

    private ChangeSet insert(ChangeSet cs) {
        KeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("""
                        INSERT INTO degisiklik_kumesi (durum, giren, olusturma_zamani, guncelleme_zamani, niyet,
                                                       bicim_surumu, govde)
                        VALUES (?, ?, ?, ?, ?, ?, ?)""")
                .params(cs.status().name(), cs.submittedBy(), utc(cs.createdAt()), utc(cs.updatedAt()), cs.intent(),
                        FORMAT_VERSION, json.writeValueAsString(cs))
                .update(key, "id");
        ChangeSet stored = cs.withId(Objects.requireNonNull(key.getKeyAs(Long.class), "üretilen kimlik"));
        appendEvent(stored);
        return stored;
    }

    private ChangeSet update(ChangeSet cs) {
        Optional<String> previous = jdbc.sql("SELECT durum FROM degisiklik_kumesi WHERE id = ? FOR UPDATE")
                .param(cs.id()).query(String.class).optional();
        if (previous.isEmpty()) {
            throw new IllegalArgumentException("Değişiklik kümesi #" + cs.id() + " yok");
        }
        jdbc.sql("UPDATE degisiklik_kumesi SET durum = ?, guncelleme_zamani = ?, bicim_surumu = ?, govde = ? WHERE id = ?")
                .params(cs.status().name(), utc(cs.updatedAt()), FORMAT_VERSION, json.writeValueAsString(cs), cs.id())
                .update();
        if (!previous.get().equals(cs.status().name())) {
            appendEvent(cs);
        }
        return cs;
    }

    private void appendEvent(ChangeSet cs) {
        StatusEvent e = StatusEvent.of(cs);
        jdbc.sql("INSERT INTO durum_gecmisi (degisiklik_kumesi_id, durum, yapan, zaman, aciklama) VALUES (?, ?, ?, ?, ?)")
                .params(cs.id(), e.status().name(), e.actor(), utc(e.at()), e.detail())
                .update();
    }

    @Override
    public Optional<ChangeSet> find(long id) {
        return jdbc.sql("SELECT id, bicim_surumu, govde FROM degisiklik_kumesi WHERE id = ?")
                .param(id).query(this::readChangeSet).optional();
    }

    @Override
    public List<ChangeSet> findAll() {
        return jdbc.sql("SELECT id, bicim_surumu, govde FROM degisiklik_kumesi ORDER BY id DESC")
                .query(this::readChangeSet).list();
    }

    @Override
    public List<ChangeSet> findByStatus(ChangeSetStatus status) {
        return jdbc.sql("SELECT id, bicim_surumu, govde FROM degisiklik_kumesi WHERE durum = ? ORDER BY id DESC")
                .param(status.name()).query(this::readChangeSet).list();
    }

    @Override
    public List<StatusEvent> history(long id) {
        return jdbc.sql("""
                        SELECT durum, yapan, zaman, aciklama FROM durum_gecmisi
                        WHERE degisiklik_kumesi_id = ? ORDER BY id""")
                .param(id)
                .query((rs, n) -> new StatusEvent(ChangeSetStatus.valueOf(rs.getString("durum")),
                        rs.getString("aciklama"), rs.getString("yapan"),
                        rs.getObject("zaman", OffsetDateTime.class).toInstant()))
                .list();
    }

    private ChangeSet readChangeSet(ResultSet rs, int rowNum) throws SQLException {
        long id = rs.getLong("id");
        int version = rs.getInt("bicim_surumu");
        if (version != FORMAT_VERSION) {
            throw new IllegalStateException("Değişiklik kümesi #" + id + " bilinmeyen biçim sürümünde kaydedilmiş: "
                    + version + " (beklenen " + FORMAT_VERSION + ")");
        }
        return json.readValue(rs.getString("govde"), ChangeSet.class).withId(id);
    }

    private static OffsetDateTime utc(Instant at) {
        return at.atOffset(ZoneOffset.UTC);
    }
}

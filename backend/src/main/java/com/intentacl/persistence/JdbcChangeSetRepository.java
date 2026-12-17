package com.intentacl.persistence;

import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetRepository;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.StatusEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Değişiklik kümelerini SQLite veritabanında saklayan depo (YB-17, SDD TK-08, SRS 2.4).
 *
 * <p>Her küme {@code degisiklik_kumesi} tablosunda bir satırdır. Sorgulanan alanlar (durum, giren,
 * zamanlar, niyet) ayrı sütunlardadır; kümenin tamamı (çeviri denemeleri, aday kurallar, çakışma
 * raporu, karar, uygulama kaydı) {@code govde} sütununda JSON olarak durur. Kümenin iç yapısı
 * değiştikçe tabloyu değiştirmek gerekmesin diye böyle seçildi; {@code bicim_surumu} sütunu eski
 * satırların yanlış okunmasını önler.
 *
 * <p>{@code durum_gecmisi} tablosu denetim izidir: küme ilk kaydedildiğinde ve durumu her değiştiğinde
 * bir satır eklenir; satırlar güncellenmez ve silinmez (SRS DB-05, tetikleyicilerle zorlanır). Küme ve
 * geçmiş satırı aynı veritabanı işleminde (transaction) yazılır.
 *
 * <p>Şema, açılışta Flyway göçleriyle kurulur ya da güncellenir ({@code db/migration}, SRS DB-04).
 *
 * <p>Bağlantı adresinde {@code foreign_keys=true} ve {@code recursive_triggers=true} bulunmalıdır
 * (SQLite ikisini de bağlantı başına açar); açılışta denetlenir. Uygulamanın adresi ayrıca {@code journal_mode=WAL} ve
 * {@code synchronous=FULL} içerir: onaylanan her yazma, süreç ya da makine çökse bile kalıcıdır.
 */
public final class JdbcChangeSetRepository implements ChangeSetRepository {

    /** {@code govde} sütunundaki JSON'un biçim sürümü. */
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
        Integer foreignKeys = jdbc.sql("PRAGMA foreign_keys").query(Integer.class).single();
        Integer recursiveTriggers = jdbc.sql("PRAGMA recursive_triggers").query(Integer.class).single();
        if (foreignKeys == null || foreignKeys != 1 || recursiveTriggers == null || recursiveTriggers != 1) {
            // foreign_keys: SRS DB-01. recursive_triggers: kapalıyken INSERT OR REPLACE bir satırı silme
            // tetikleyicisine yakalanmadan değiştirebilir (SRS DB-05).
            throw new IllegalStateException("SQLite bağlantısında foreign_keys ve recursive_triggers açık olmalı; "
                    + "bağlantı adresine ekleyin (ör. jdbc:sqlite:data/intentacl.db?foreign_keys=true"
                    + "&recursive_triggers=true)");
        }
        Flyway.configure().dataSource(dataSource).locations(MIGRATIONS).load().migrate();
    }

    @Override
    public ChangeSet save(ChangeSet changeSet) {
        Objects.requireNonNull(changeSet, "changeSet");
        return tx.execute(status -> changeSet.id() == 0 ? insert(changeSet) : update(changeSet));
    }

    private ChangeSet insert(ChangeSet cs) {
        long id = jdbc.sql("""
                        INSERT INTO degisiklik_kumesi (durum, giren, olusturma_zamani, guncelleme_zamani, niyet,
                                                       bicim_surumu, govde)
                        VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id""")
                .params(cs.status().name(), cs.submittedBy(), cs.createdAt().toString(), cs.updatedAt().toString(),
                        cs.intent(), FORMAT_VERSION, json.writeValueAsString(cs))
                .query(Long.class).single();
        ChangeSet stored = cs.withId(id);
        appendEvent(stored);
        return stored;
    }

    private ChangeSet update(ChangeSet cs) {
        // İşlemin ilk deyimi bir yazmadır: SQLite yazma kilidini hemen alır. Önce okuyup sonra yazmak,
        // aynı anda yazan başka bir bağlantı varken kilit yükseltmesinde SQLITE_BUSY ile düşebilirdi.
        StatusEvent e = StatusEvent.of(cs);
        jdbc.sql("""
                        INSERT INTO durum_gecmisi (degisiklik_kumesi_id, durum, yapan, zaman, aciklama)
                        SELECT ?, ?, ?, ?, ?
                        WHERE EXISTS (SELECT 1 FROM degisiklik_kumesi WHERE id = ? AND durum <> ?)""")
                .params(cs.id(), e.status().name(), e.actor(), e.at().toString(), e.detail(), cs.id(),
                        cs.status().name())
                .update();
        int updated = jdbc.sql("""
                        UPDATE degisiklik_kumesi SET durum = ?, guncelleme_zamani = ?, bicim_surumu = ?, govde = ?
                        WHERE id = ?""")
                .params(cs.status().name(), cs.updatedAt().toString(), FORMAT_VERSION, json.writeValueAsString(cs),
                        cs.id())
                .update();
        if (updated == 0) {
            throw new IllegalArgumentException("Değişiklik kümesi #" + cs.id() + " yok");
        }
        return cs;
    }

    private void appendEvent(ChangeSet cs) {
        StatusEvent e = StatusEvent.of(cs);
        jdbc.sql("INSERT INTO durum_gecmisi (degisiklik_kumesi_id, durum, yapan, zaman, aciklama) VALUES (?, ?, ?, ?, ?)")
                .params(cs.id(), e.status().name(), e.actor(), e.at().toString(), e.detail())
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
                        rs.getString("aciklama"), rs.getString("yapan"), Instant.parse(rs.getString("zaman"))))
                .list();
    }

    /**
     * Veritabanının tutarlı bir kopyasını verilen dosyaya yazar (SRS DB-06). Uygulama çalışırken
     * alınabilir ({@code VACUUM INTO}); geri yüklemek için uygulama kapalıyken kopya veritabanı
     * dosyasının yerine konur.
     *
     * @throws IllegalArgumentException hedef dosya zaten varsa
     */
    public void backupTo(Path target) {
        Path file = target.toAbsolutePath();
        if (Files.exists(file)) {
            throw new IllegalArgumentException("Yedek dosyası zaten var: " + file);
        }
        // Önce aynı klasörde geçici bir dosyaya yazılır, bitince adı verilir: yedek alınırken süreç
        // kapanırsa yarım dosya geçerli bir yedek adıyla kalmaz.
        Path partial = file.resolveSibling(file.getFileName() + ".yaziliyor");
        try {
            Files.deleteIfExists(partial);
            jdbc.sql("VACUUM INTO ?").param(partial.toString()).update();
            Files.move(partial, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Yedek yazılamadı: " + file, e);
        } finally {
            try {
                Files.deleteIfExists(partial);
            } catch (IOException ignored) {
                // geçici dosya kalırsa yedek adıyla karışmaz
            }
        }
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
}

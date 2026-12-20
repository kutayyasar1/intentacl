package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.conflict.Conflict;
import com.intentacl.conflict.ConflictReport;
import com.intentacl.conflict.ConflictType;
import com.intentacl.conflict.Severity;
import com.intentacl.rule.AclRule;
import com.intentacl.translation.TranslationAttempt;
import com.intentacl.translation.TranslationResult;
import com.intentacl.validation.RuleOperation;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import com.intentacl.workflow.Decision;
import com.intentacl.workflow.PlannedChange;
import com.intentacl.workflow.StatusEvent;
import com.intentacl.workflow.TranslationSummary;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Veritabanı deposu (YB-17, SQLite): kayıtların kalıcılığı, durum geçmişi, biçim ve SRS DB gereksinimleri. */
class JdbcChangeSetRepositoryTest {

    // Nanosaniyeli zamanlar: JSON'daki ve sütundaki değer aynı kalmalı
    static final Instant T0 = Instant.parse("2026-12-17T10:00:00.123456789Z");
    static final Instant T1 = Instant.parse("2026-12-17T10:05:00.987654321Z");

    DataSource db = TestDatabases.fresh();
    JdbcChangeSetRepository repo = new JdbcChangeSetRepository(db);

    /** Bütün alan türlerini taşıyan bir küme: ekleme ve silme, çakışma, denemeler, karar, kayıt. */
    static ChangeSet sample(ChangeSetStatus status, Decision decision, List<String> log) {
        AclRule add = AclRule.of("c1", 1000, "ret", "10.0.3.0/24", "10.0.1.10/32", "tcp", "20-25");
        AclRule del = AclRule.of("c2", 2000, "izin", "any", "10.0.2.20/32", "icmp", "any");
        TranslationAttempt bad = new TranslationAttempt(1, "ollama", "qwen", "v4", "bozuk \"çıktı\"\n", 1200, 300, 40,
                0.0, TranslationAttempt.Status.PARSE_ERROR, List.of("JSON yok"), T0);
        TranslationAttempt ok = new TranslationAttempt(2, "ollama", "qwen", "v4", "{\"durum\":\"tamam\"}", 900, 310, 60,
                0.25, TranslationAttempt.Status.OK, List.of(), T0);
        return new ChangeSet(0, "Misafirler web sunucusuna erişemesin; ğüşıöç", "uzman", T0, T1, status,
                "açıklama", new TranslationSummary(TranslationResult.Outcome.TRANSLATED, null, null, List.of(bad, ok)),
                List.of(new PlannedChange(RuleOperation.ADD, add, "guest_net", "web_server", "20-25", "gerekçe",
                                List.of()),
                        new PlannedChange(RuleOperation.DELETE, del, "any", "db_server", "any", "sil",
                                List.of("0000000000000001/5", "0000000000000002/5"))),
                new ConflictReport(List.of(new Conflict(ConflictType.SHADOWING, Severity.WARNING, "c1",
                        "0000000000000001/3", "10.0.3.0/24 → 10.0.1.10/32", "gölgeleme"))),
                decision, log);
    }

    static ChangeSet withStatus(ChangeSet cs, ChangeSetStatus status, String detail) {
        return with(cs, status, detail, cs.decision(), cs.applyLog());
    }

    static ChangeSet with(ChangeSet cs, ChangeSetStatus status, String detail, Decision decision, List<String> log) {
        return new ChangeSet(cs.id(), cs.intent(), cs.submittedBy(), cs.createdAt(), T1, status, detail,
                cs.translation(), cs.changes(), cs.conflicts(), decision, log);
    }

    @Test
    void everyFieldSurvivesTheRoundTrip() {
        ChangeSet saved = repo.save(sample(ChangeSetStatus.APPLIED, new Decision(true, "onaylayan", "uygun", T1),
                List.of("eklendi: x", "silindi: y")));

        assertThat(saved.id()).isEqualTo(1);
        assertThat(repo.find(1)).contains(saved);
        assertThat(repo.find(2)).isEmpty();
    }

    @Test
    void recordsSurviveReopeningTheDatabaseFile(@TempDir Path dir) {
        Path file = dir.resolve("intentacl.db");
        ChangeSet first = new JdbcChangeSetRepository(TestDatabases.at(file))
                .save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));

        JdbcChangeSetRepository reopened = new JdbcChangeSetRepository(TestDatabases.at(file));
        assertThat(reopened.find(first.id())).contains(first);
        assertThat(reopened.save(sample(ChangeSetStatus.BLOCKED, null, List.of())).id()).isEqualTo(first.id() + 1);
        assertThat(reopened.findAll()).extracting(ChangeSet::id).containsExactly(2L, 1L);
        assertThat(reopened.history(first.id())).hasSize(1);
    }

    @Test
    void historyGrowsOnlyWhenTheStatusChanges() {
        ChangeSet cs = repo.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));
        Decision approval = new Decision(true, "onaylayan", null, T1);
        ChangeSet applying = repo.save(with(cs, ChangeSetStatus.APPLYING, "uygulanıyor", approval, List.of()));
        repo.save(with(applying, ChangeSetStatus.APPLYING, "uygulanıyor", approval, List.of("eklendi: x")));
        repo.save(withStatus(repo.find(cs.id()).orElseThrow(), ChangeSetStatus.APPLIED, "1 değişiklik uygulandı."));

        assertThat(repo.history(cs.id())).containsExactly(
                new StatusEvent(ChangeSetStatus.PENDING_APPROVAL, "açıklama", "uzman", T1),
                new StatusEvent(ChangeSetStatus.APPLYING, "uygulanıyor", "onaylayan", T1),
                new StatusEvent(ChangeSetStatus.APPLIED, "1 değişiklik uygulandı.", "onaylayan", T1));
        assertThat(repo.find(cs.id()).orElseThrow().applyLog()).containsExactly("eklendi: x");
        assertThat(repo.history(99)).isEmpty();
    }

    @Test
    void updatingAnUnknownChangeSetFailsAndWritesNothing() {
        ChangeSet ghost = sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()).withId(7);

        assertThatThrownBy(() -> repo.save(ghost)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("#7");
        assertThat(repo.findAll()).isEmpty();
        assertThat(JdbcClient.create(db).sql("SELECT COUNT(*) FROM durum_gecmisi").query(Integer.class).single()).isZero();
    }

    @Test
    void schemaCreationIsRepeatable() {
        repo.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));
        assertThat(new JdbcChangeSetRepository(db).findAll()).hasSize(1);
    }

    @Test
    void unknownFieldsInStoredJsonAreIgnored() {
        repo.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));
        JdbcClient jdbc = JdbcClient.create(db);
        String body = jdbc.sql("SELECT govde FROM degisiklik_kumesi WHERE id = 1").query(String.class).single();
        jdbc.sql("UPDATE degisiklik_kumesi SET govde = ? WHERE id = 1").param("{\"yeniAlan\":1," + body.substring(1)).update();

        assertThat(repo.find(1)).isPresent();
    }

    @Test
    void rowsWrittenInAnotherFormatAreNotMisread() {
        repo.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));
        JdbcClient.create(db).sql("UPDATE degisiklik_kumesi SET bicim_surumu = 2 WHERE id = 1").update();

        assertThatThrownBy(() -> repo.find(1)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("biçim sürümü");
    }

    @Test
    void statusQueryDoesNotReadOtherRows() {
        repo.save(sample(ChangeSetStatus.APPLIED, null, List.of()));
        ChangeSet applying = repo.save(sample(ChangeSetStatus.APPLYING, null, List.of()));
        // Eski, okunamayan bir kayıt açılıştaki kesinti denetimini durdurmamalı
        JdbcClient.create(db).sql("UPDATE degisiklik_kumesi SET govde = '{bozuk' WHERE id = 1").update();

        assertThat(repo.findByStatus(ChangeSetStatus.APPLYING)).containsExactly(applying);
        assertThat(repo.findByStatus(ChangeSetStatus.REJECTED)).isEmpty();
    }

    @Test
    void schemaIsVersionedByMigrations() {
        // SRS DB-04
        JdbcClient jdbc = JdbcClient.create(db);
        assertThat(jdbc.sql("SELECT \"version\" FROM \"flyway_schema_history\" WHERE \"success\" AND \"version\" IS NOT NULL")
                .query(String.class).list()).containsExactly("1", "2", "3", "4", "5", "6", "7");
    }

    @Test
    void historyRowsMustBelongToAChangeSet() {
        // SRS DB-01
        assertThatThrownBy(() -> JdbcClient.create(db).sql("""
                        INSERT INTO durum_gecmisi (degisiklik_kumesi_id, durum, yapan, zaman, aciklama)
                        VALUES (42, 'APPLIED', 'x', '2026-12-17T10:00:00Z', 'x')""").update())
                .hasMessageContaining("FOREIGN KEY");
    }

    @Test
    void recordsCannotBeDeletedAndHistoryCannotBeRewritten() {
        // SRS DB-05: ret ve iptal yalnızca durum alanıyla; denetim izi değişmez
        repo.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of()));
        JdbcClient jdbc = JdbcClient.create(db);

        assertThatThrownBy(() -> jdbc.sql("DELETE FROM degisiklik_kumesi WHERE id = 1").update())
                .hasMessageContaining("silinemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM durum_gecmisi").update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> jdbc.sql("UPDATE durum_gecmisi SET yapan = 'başkası'").update())
                .hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("""
                        INSERT OR REPLACE INTO durum_gecmisi (id, degisiklik_kumesi_id, durum, yapan, zaman, aciklama)
                        VALUES (1, 1, 'APPLIED', 'başkası', '2026-12-17T10:00:00Z', 'x')""").update())
                .hasMessageContaining("silinemez");
        assertThat(repo.history(1)).singleElement().extracting(StatusEvent::actor).isEqualTo("uzman");
    }

    @Test
    void foreignKeysMustBeSwitchedOnInTheConnection(@TempDir Path dir) {
        String plain = "jdbc:sqlite:" + dir.resolve("x.db").toAbsolutePath().toString().replace('\\', '/');
        assertThatThrownBy(() -> new JdbcChangeSetRepository(new org.springframework.jdbc.datasource.DriverManagerDataSource(plain)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("foreign_keys=true");
        String noRecursive = plain + "?foreign_keys=true";
        assertThatThrownBy(() -> new JdbcChangeSetRepository(new org.springframework.jdbc.datasource.DriverManagerDataSource(noRecursive)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("recursive_triggers");
    }

    @Test
    void backupIsOneCallAndRestoresEverything(@TempDir Path dir) {
        // SRS DB-06; POST /api/admin/backup bunu çağırır
        ChangeSet cs = repo.save(sample(ChangeSetStatus.APPLIED, new Decision(true, "onaylayan", null, T1),
                List.of("eklendi: x")));
        Path copy = dir.resolve("yedek.db");
        repo.backupTo(copy);

        JdbcChangeSetRepository restored = new JdbcChangeSetRepository(TestDatabases.at(copy));
        assertThat(restored.find(cs.id())).contains(cs);
        assertThat(restored.history(cs.id())).isEqualTo(repo.history(cs.id()));
        assertThat(restored.save(sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of())).id()).isEqualTo(2);
        assertThatThrownBy(() -> repo.backupTo(copy)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zaten var");
        assertThat(dir.resolve("yedek.db.yaziliyor")).doesNotExist();
        assertThatThrownBy(() -> repo.backupTo(dir.resolve("yok/yedek.db"))).isInstanceOf(RuntimeException.class);
        assertThat(dir.resolve("yok")).doesNotExist();
    }
}

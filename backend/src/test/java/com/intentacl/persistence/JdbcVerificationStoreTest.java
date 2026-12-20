package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.verification.VerificationResult;
import com.intentacl.verification.VerificationResult.Expected;
import com.intentacl.verification.VerificationResult.Verdict;
import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Doğrulama sonuçlarının kalıcı kaydı (SRS FR-38). */
class JdbcVerificationStoreTest {

    @Test
    void runsAreNumberedPerChangeSetAndRowsAreAppendOnly() {
        javax.sql.DataSource ds = TestDatabases.fresh();
        JdbcChangeSetRepository sets = new JdbcChangeSetRepository(ds);
        ChangeSet a = sets.save(JdbcChangeSetRepositoryTest.sample(ChangeSetStatus.APPLIED, null, List.of()));
        ChangeSet b = sets.save(JdbcChangeSetRepositoryTest.sample(ChangeSetStatus.APPLIED, null, List.of()));
        JdbcVerificationStore store = new JdbcVerificationStore(ds);
        Instant t = Instant.parse("2026-12-20T10:00:00Z");
        VerificationResult ok = new VerificationResult(0, t, "#r [1000] ret …", "ekle", "guest1", "10.0.1.10", "tcp", 22,
                Expected.ERISIM_YOK, false, Verdict.UYUMLU, "ret kuralı karar verdi");
        VerificationResult skipped = new VerificationResult(0, t, "#r2", "sil", "", "", "", null, Expected.BELIRSIZ, null,
                Verdict.ATLANDI, "host yok");

        assertThat(store.latest(a.id())).isEmpty();
        assertThat(store.append(a.id(), List.of())).isEmpty();
        assertThat(store.append(a.id(), List.of(ok, skipped))).allMatch(r -> r.run() == 1);
        assertThat(store.append(b.id(), List.of(ok))).allMatch(r -> r.run() == 1);
        assertThat(store.append(a.id(), List.of(skipped))).allMatch(r -> r.run() == 2);

        assertThat(store.latest(a.id())).containsExactly(skipped.withRun(2));
        assertThat(store.latest(b.id())).containsExactly(ok.withRun(1));

        JdbcClient jdbc = JdbcClient.create(ds);
        assertThat(jdbc.sql("SELECT count(*) FROM dogrulama_sonucu").query(Integer.class).single()).isEqualTo(4);
        assertThatThrownBy(() -> jdbc.sql("UPDATE dogrulama_sonucu SET sonuc = 'UYUMSUZ'").update())
                .hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM dogrulama_sonucu").update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> store.append(999, List.of(ok))).hasMessageContaining("FOREIGN KEY");
    }
}

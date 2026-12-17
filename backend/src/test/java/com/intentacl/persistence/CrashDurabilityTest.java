package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Çökmeye dayanıklılık (YB-17): kayıt yazan süreç, kayıt biter bitmez öldürülmüş gibi durdurulur
 * ({@link CrashWriter}) ve bu üç kez, her seferinde aynı dosya yeniden açılarak yinelenir. Sonunda
 * onaylanmış (commit edilmiş) her kayıt yerinde, kimlikler boşluksuz ve veritabanı tutarlı olmalıdır.
 *
 * <p>Bu test, önceki H2 veritabanında gerçek ortamda görülen hatayı yakalamak için yazıldı: süreç
 * birkaç kez öldürülüp yeniden açılınca son kayıtlar kayboluyor ve yabancı anahtar dizini tablodan
 * ayrışıyordu.
 */
class CrashDurabilityTest {

    @Test
    void committedChangeSetsSurviveRepeatedProcessKills(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("intentacl.db");
        for (int round = 1; round <= 3; round++) {
            String out = runWriter(file, 2);
            assertThat(out).contains("KAYDEDILDI " + (round * 2));
        }

        JdbcChangeSetRepository repo = new JdbcChangeSetRepository(TestDatabases.at(file));
        assertThat(repo.findAll()).extracting(ChangeSet::id).containsExactly(6L, 5L, 4L, 3L, 2L, 1L);
        assertThat(repo.findByStatus(ChangeSetStatus.APPLYING)).extracting(ChangeSet::id).containsExactly(6L, 4L, 2L);
        assertThat(repo.history(6)).extracting(e -> e.status()).containsExactly(
                ChangeSetStatus.PENDING_APPROVAL, ChangeSetStatus.APPLYING);
        JdbcClient jdbc = JdbcClient.create(TestDatabases.at(file));
        assertThat(jdbc.sql("PRAGMA integrity_check").query(String.class).single()).isEqualTo("ok");
        assertThat(jdbc.sql("PRAGMA foreign_key_check").query().listOfRows()).isEmpty();
    }

    private static String runWriter(Path file, int count) throws IOException, InterruptedException {
        String java = ProcessHandle.current().info().command().orElse("java");
        Process p = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"),
                CrashWriter.class.getName(), file.toString(), String.valueOf(count))
                .redirectErrorStream(true).start();
        assertThat(p.waitFor(60, TimeUnit.SECONDS)).as("yazar süreci bitmeli").isTrue();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(p.exitValue()).as(out).isEqualTo(137);
        return out;
    }

}

package com.intentacl.persistence;

import com.intentacl.workflow.ChangeSet;
import com.intentacl.workflow.ChangeSetStatus;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Path;
import java.util.List;

/**
 * {@link CrashDurabilityTest} için ayrı JVM'de çalışan yazar: uygulama gibi bağlantı havuzu açar, verilen
 * sayıda küme kaydeder, birini APPLYING'e geçirir ve kayıtlar biter bitmez JVM'i
 * {@link Runtime#halt(int)} ile durdurur. halt kapanış kancalarını çalıştırmaz, bağlantıları kapatmaz:
 * süreç öldürülmüş gibidir.
 */
public final class CrashWriter {

    public static void main(String[] args) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(TestDatabases.url(Path.of(args[0])));
        config.setMaximumPoolSize(4);
        HikariDataSource pool = new HikariDataSource(config);
        JdbcChangeSetRepository repo = new JdbcChangeSetRepository(pool);
        int count = Integer.parseInt(args[1]);
        long last = 0;
        for (int i = 0; i < count; i++) {
            last = repo.save(JdbcChangeSetRepositoryTest.sample(ChangeSetStatus.PENDING_APPROVAL, null, List.of())).id();
        }
        ChangeSet cs = repo.find(last).orElseThrow();
        repo.save(JdbcChangeSetRepositoryTest.withStatus(cs, ChangeSetStatus.APPLYING, "uygulanıyor"));
        System.out.println("KAYDEDILDI " + last);
        System.out.flush();
        Runtime.getRuntime().halt(137);
    }
}

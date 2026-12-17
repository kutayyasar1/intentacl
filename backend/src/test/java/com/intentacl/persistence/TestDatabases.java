package com.intentacl.persistence;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Testler için ayrı, boş SQLite veritabanları (target/test-db altında dosyada; SQLite'ın bellek kipi bağlantı başınadır). */
public final class TestDatabases {

    /** Uygulamanın kullandığı bağlantı seçenekleri (application.properties ile aynı). */
    public static final String OPTIONS = "?foreign_keys=true&recursive_triggers=true&journal_mode=WAL&synchronous=FULL&busy_timeout=5000";

    private TestDatabases() {
    }

    /** Yeni, boş bir veritabanı. */
    public static DataSource fresh() {
        try {
            // target/ altında: mvn clean siler (deleteOnExit dolu klasörü silemez)
            Path root = Files.createDirectories(Path.of("target", "test-db"));
            return at(Files.createTempDirectory(root, "t").resolve("test.db"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Verilen dosyadaki veritabanı; her bağlantı yeni açılır (havuz yok). */
    public static DataSource at(Path file) {
        return new DriverManagerDataSource(url(file));
    }

    public static String url(Path file) {
        return "jdbc:sqlite:" + file.toAbsolutePath().toString().replace('\\', '/') + OPTIONS;
    }
}

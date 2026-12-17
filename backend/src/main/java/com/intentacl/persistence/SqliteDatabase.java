package com.intentacl.persistence;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Veritabanını açılışta denetleyip şemasını kurar; bütün JDBC depoları bunu çağırır. */
final class SqliteDatabase {

    /** Şema göçlerinin yeri (SRS DB-04). */
    static final String MIGRATIONS = "classpath:db/migration";

    private SqliteDatabase() {
    }

    /**
     * Bağlantının {@code foreign_keys} ve {@code recursive_triggers} ile açıldığını denetler, sonra
     * Flyway göçlerini uygular (yinelenebilir: uygulanmış göçler atlanır).
     */
    static void prepare(DataSource dataSource) {
        JdbcClient jdbc = JdbcClient.create(dataSource);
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
}

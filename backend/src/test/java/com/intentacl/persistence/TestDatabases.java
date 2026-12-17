package com.intentacl.persistence;

import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Testler için bellekte, birbirinden ayrı H2 veritabanları. */
public final class TestDatabases {

    private TestDatabases() {
    }

    /** Yeni, boş bir veritabanı; son bağlantı kapansa da test boyunca yaşar. */
    public static DataSource fresh() {
        return new DriverManagerDataSource("jdbc:h2:mem:t" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
    }
}

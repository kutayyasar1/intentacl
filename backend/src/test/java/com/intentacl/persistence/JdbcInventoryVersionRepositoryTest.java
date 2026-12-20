package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;
import com.intentacl.context.InventoryVersion;
import java.time.Instant;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Envanter sürümlerinin veritabanında saklanması (UI-08). */
class JdbcInventoryVersionRepositoryTest {

    final DataSource db = TestDatabases.fresh();
    final JdbcInventoryVersionRepository repository = new JdbcInventoryVersionRepository(db);
    final JdbcClient jdbc = JdbcClient.create(db);

    static InventoryVersion version(String summary, InventoryObject... objects) {
        return new InventoryVersion(0, Instant.parse("2026-12-20T10:00:00Z"), "yonetici", summary, List.of(objects));
    }

    @Test
    void versionsAreAppendedAndTheLatestIsRead() {
        assertThat(repository.latest()).isEmpty();
        InventoryObject web = new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10", "web “sunucusu”");
        InventoryObject https = new InventoryObject("https", InventoryObjectType.SERVICE, "tcp/443", "");
        InventoryVersion first = repository.append(version("eklendi: web_server", web), 0);
        InventoryVersion second = repository.append(version("eklendi: https", web, https), 1);

        assertThat(first.id()).isEqualTo(1);
        assertThat(second.id()).isEqualTo(2);
        assertThat(repository.latest()).contains(second);
        assertThatThrownBy(() -> repository.append(second, 2)).isInstanceOf(IllegalArgumentException.class);
        // Son sürüm beklenen değilse eklenmez (başka bir uygulama araya girmiş)
        assertThatThrownBy(() -> repository.append(version("eski", web), 1))
                .isInstanceOf(com.intentacl.context.InventoryException.Conflict.class).hasMessageContaining("#1");
        assertThat(repository.latest()).contains(second);
    }

    @Test
    void versionsCannotBeChangedOrDeleted() {
        repository.append(version("eklendi: a1", new InventoryObject("a1", InventoryObjectType.HOST, "10.0.0.1", "")), 0);
        assertThatThrownBy(() -> jdbc.sql("UPDATE envanter_surumu SET yapan = 'baskasi'").update())
                .hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM envanter_surumu").update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> jdbc.sql("INSERT OR REPLACE INTO envanter_surumu (id, zaman, yapan, ozet, govde) "
                + "VALUES (1, 'z', 'baskasi', '', '{}')").update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO envanter_surumu (zaman, yapan, ozet, govde) "
                + "VALUES ('z', 'yonetici', '', 'bozuk')").update()).hasMessageContaining("CHECK");
        assertThat(repository.latest().orElseThrow().actor()).isEqualTo("yonetici");
    }
}

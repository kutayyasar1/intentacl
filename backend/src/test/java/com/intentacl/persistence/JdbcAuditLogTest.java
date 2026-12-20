package com.intentacl.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.audit.AuditEvent;
import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditQuery;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Denetim kaydı tablosu (YB-15, SQLite): gidiş-dönüş, sorgular, değiştirilemezlik. */
class JdbcAuditLogTest {

    static final Instant T0 = Instant.parse("2026-12-20T09:00:00.123456789Z");

    final DataSource db = TestDatabases.fresh();
    final JdbcAuditLog log = new JdbcAuditLog(db);

    static AuditEvent event(String actor, AuditEventType type, String target) {
        return new AuditEvent(0, T0, actor, "127.0.0.1", type, target, "ayrıntı: ğüşiöç “tırnak”");
    }

    @Test
    void eventsSurviveTheRoundTripNewestFirst() {
        AuditEvent first = log.append(event("ayse", AuditEventType.NIYET_GIRILDI, "küme #1"));
        AuditEvent second = log.append(event("uzman", AuditEventType.KUME_ONAYLANDI, "küme #1"));

        assertThat(first.id()).isPositive();
        assertThat(second.id()).isGreaterThan(first.id());
        assertThat(log.find(new AuditQuery(null, null, null, 10))).containsExactly(second, first);
        // Ayrı bir depo nesnesi aynı veriyi görür (kalıcı)
        assertThat(new JdbcAuditLog(db).find(new AuditQuery(null, null, null, 10))).containsExactly(second, first);
    }

    @Test
    void queriesFilterByTypeActorAndPage() {
        for (int i = 0; i < 6; i++) {
            log.append(event(i % 2 == 0 ? "ayse" : "uzman", i < 4 ? AuditEventType.OTURUM_ACILDI
                    : AuditEventType.YETKISIZ_ISTEK, ""));
        }
        assertThat(log.find(new AuditQuery(AuditEventType.YETKISIZ_ISTEK, null, null, 10)))
                .extracting(AuditEvent::id).containsExactly(6L, 5L);
        assertThat(log.find(new AuditQuery(null, "uzman", null, 10))).extracting(AuditEvent::id)
                .containsExactly(6L, 4L, 2L);
        assertThat(log.find(new AuditQuery(null, null, 5L, 3))).extracting(AuditEvent::id).containsExactly(4L, 3L, 2L);
        assertThat(log.find(new AuditQuery(AuditEventType.OTURUM_ACILDI, "ayse", 3L, 10)))
                .extracting(AuditEvent::id).containsExactly(1L);
    }

    @Test
    void rowsCanNeitherBeChangedNorDeleted() {
        AuditEvent saved = log.append(event("ayse", AuditEventType.OTURUM_ACILDI, ""));
        JdbcClient jdbc = JdbcClient.create(db);

        assertThatThrownBy(() -> jdbc.sql("UPDATE denetim_kaydi SET yapan = 'baskasi'").update())
                .hasMessageContaining("değiştirilemez");
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM denetim_kaydi").update()).hasMessageContaining("silinemez");
        // REPLACE önce eski satırı siler; özyinelemeli tetikleyiciler açık olduğu için silme tetikleyicisi çalışır
        assertThatThrownBy(() -> jdbc.sql("INSERT OR REPLACE INTO denetim_kaydi (id, zaman, yapan, adres, olay, hedef, "
                + "ayrinti) VALUES (?, '2026-12-20T10:00:00Z', 'baskasi', '', 'OTURUM_ACILDI', '', '')")
                .param(saved.id()).update()).hasMessageContaining("silinemez");
        assertThatThrownBy(() -> log.append(saved)).isInstanceOf(IllegalArgumentException.class);
        assertThat(log.find(new AuditQuery(null, null, null, 10))).containsExactly(saved);
    }

    @Test
    void theTableRejectsMalformedRows() {
        JdbcClient jdbc = JdbcClient.create(db);
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO denetim_kaydi (zaman, yapan, adres, olay, hedef, ayrinti) "
                + "VALUES ('2026-12-20T09:00:00Z', '', '', 'OTURUM_ACILDI', '', '')").update())
                .hasMessageContaining("CHECK");
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO denetim_kaydi (zaman, yapan, adres, olay, hedef, ayrinti) "
                + "VALUES ('2026-12-20T09:00:00Z', 'ayse', '', 'OTURUM_ACILDI', '', X'00')").update())
                .hasMessageContaining("cannot store");
    }
}

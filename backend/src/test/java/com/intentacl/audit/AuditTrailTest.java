package com.intentacl.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Denetim kaydını yazan hizmet ve bellekteki depo (YB-15). */
class AuditTrailTest {

    static final Instant T0 = Instant.parse("2026-12-20T09:00:00Z");
    static final Clock CLOCK = Clock.fixed(T0, ZoneOffset.UTC);

    final InMemoryAuditLog log = new InMemoryAuditLog();
    final AuditTrail trail = new AuditTrail(log, CLOCK);

    static AuditQuery all() {
        return new AuditQuery(null, null, null, 100);
    }

    @Test
    void recordsWhoWhatWhenAndWhere() {
        trail.record("ayse", "10.0.0.5", AuditEventType.NIYET_GIRILDI, "küme #1", "sonuç: PENDING_APPROVAL");
        trail.record("uzman", null, AuditEventType.KUME_ONAYLANDI, null, null);

        List<AuditEvent> events = trail.find(all());
        assertThat(events).hasSize(2);
        assertThat(events.get(0)).isEqualTo(new AuditEvent(2, T0, "uzman", "", AuditEventType.KUME_ONAYLANDI, "", ""));
        assertThat(events.get(1)).isEqualTo(new AuditEvent(1, T0, "ayse", "10.0.0.5", AuditEventType.NIYET_GIRILDI,
                "küme #1", "sonuç: PENDING_APPROVAL"));
    }

    @Test
    void untrustedTextIsCleanedAndBounded() {
        // Başarısız oturum açmada ad istemciden gelir: satır sonu ve aşırı uzunluk kayda geçmemeli
        trail.record(" kötü\nad\t ", "", AuditEventType.OTURUM_ACILAMADI, "", "x".repeat(5000));
        trail.record("   ", "", AuditEventType.OTURUM_ACILAMADI, "", "");
        trail.record("a".repeat(300), "", AuditEventType.OTURUM_ACILAMADI, "", "");

        List<AuditEvent> events = trail.find(all());
        assertThat(events.get(2).actor()).isEqualTo("kötü ad");
        assertThat(events.get(2).detail()).hasSize(AuditTrail.MAX_TEXT).endsWith("…");
        assertThat(events.get(1).actor()).isEqualTo("?");
        assertThat(events.get(0).actor()).hasSize(AuditTrail.MAX_ACTOR).endsWith("…");
    }

    @Test
    void shorteningNeverSplitsASurrogatePair() {
        String emoji = "\uD83D\uDE00";
        String text = "a".repeat(8) + emoji + "bbbb";
        // Kesim noktası çiftin ortasına düşüyor: çift bütünüyle atılır
        assertThat(AuditTrail.clean(text, 10)).isEqualTo("a".repeat(8) + "…");
        assertThat(AuditTrail.clean("a".repeat(7) + emoji + "bbbb", 10)).isEqualTo("a".repeat(7) + emoji + "…");
        assertThat(AuditTrail.clean(null, 10)).isEmpty();
    }

    @Test
    void aBrokenStoreDoesNotStopTheOperation() {
        AuditTrail broken = new AuditTrail(new AuditLog() {
            @Override
            public AuditEvent append(AuditEvent event) {
                throw new IllegalStateException("disk dolu");
            }

            @Override
            public List<AuditEvent> find(AuditQuery query) {
                return List.of();
            }
        }, CLOCK);
        broken.record("ayse", "", AuditEventType.OTURUM_ACILDI, "", "");
        assertThat(broken.find(all())).isEmpty();
    }

    @Test
    void discardingTrailKeepsNothing() {
        AuditTrail none = AuditTrail.discarding();
        none.record("ayse", "", AuditEventType.OTURUM_ACILDI, "", "");
        assertThat(none.find(all())).isEmpty();
    }

    @Test
    void queriesFilterByTypeActorAndPage() {
        for (int i = 0; i < 5; i++) {
            trail.record(i % 2 == 0 ? "ayse" : "uzman", "", i < 3 ? AuditEventType.OTURUM_ACILDI
                    : AuditEventType.OTURUM_KAPATILDI, "", "#" + (i + 1));
        }
        assertThat(log.find(new AuditQuery(AuditEventType.OTURUM_ACILDI, null, null, 10)))
                .extracting(AuditEvent::id).containsExactly(3L, 2L, 1L);
        assertThat(log.find(new AuditQuery(null, "ayse", null, 10))).extracting(AuditEvent::id)
                .containsExactly(5L, 3L, 1L);
        assertThat(log.find(new AuditQuery(null, null, 4L, 2))).extracting(AuditEvent::id).containsExactly(3L, 2L);
        assertThat(log.find(new AuditQuery(AuditEventType.OTURUM_KAPATILDI, "uzman", null, 10)))
                .extracting(AuditEvent::id).containsExactly(4L);
    }

    @Test
    void invalidInputIsRejected() {
        assertThatThrownBy(() -> new AuditQuery(null, null, null, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AuditQuery(null, null, null, AuditQuery.MAX_LIMIT + 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AuditEvent(0, T0, "", "", AuditEventType.OTURUM_ACILDI, "", ""))
                .isInstanceOf(IllegalArgumentException.class);
        AuditEvent saved = log.append(new AuditEvent(0, T0, "ayse", "", AuditEventType.OTURUM_ACILDI, "", ""));
        assertThatThrownBy(() -> log.append(saved)).isInstanceOf(IllegalArgumentException.class);
        assertThat(AuditEventType.YETKISIZ_ISTEK.label()).isEqualTo("Yetkisiz istek");
    }
}

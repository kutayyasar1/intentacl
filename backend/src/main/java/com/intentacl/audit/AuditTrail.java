package com.intentacl.audit;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Denetim kaydını yazan hizmet. Metinler sınırlanır (ör. başarısız oturum açmada denenen ad
 * istemciden gelir ve her uzunlukta olabilir), denetim karakterleri boşluğa çevrilir.
 *
 * <p>Kayıt yazılamazsa işlem durdurulmaz, hata günlüğe yazılır: denetim deposundaki bir arıza oturum
 * açmayı ya da ağa uygulanmış bir değişikliğin yanıtını engellememeli. Kayıt, işlemle aynı veritabanı
 * işleminde yazılmaz; işlem başarıyla bittikten sonra yazılır.
 */
public class AuditTrail {

    private static final Logger LOG = LoggerFactory.getLogger(AuditTrail.class);

    /** Kullanıcının değil sistemin yaptığı işlemlerde "yapan". */
    public static final String SYSTEM = "sistem";
    static final int MAX_ACTOR = 100;
    static final int MAX_TEXT = 2000;

    private final AuditLog log;
    private final Clock clock;

    public AuditTrail(AuditLog log, Clock clock) {
        this.log = Objects.requireNonNull(log, "log");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Hiçbir yere yazmayan, denetim kaydı istenmeyen testler için. */
    public static AuditTrail discarding() {
        return new AuditTrail(new AuditLog() {
            @Override
            public AuditEvent append(AuditEvent event) {
                return event;
            }

            @Override
            public List<AuditEvent> find(AuditQuery query) {
                return List.of();
            }
        }, Clock.systemUTC());
    }

    /**
     * Olayı kaydeder.
     *
     * @param actor   işlemi yapan; boşsa "?" yazılır
     * @param address isteğin geldiği adres; {@code null} olabilir
     * @param target  işlemin nesnesi; {@code null} olabilir
     * @param detail  ayrıntı; {@code null} olabilir
     */
    public void record(String actor, String address, AuditEventType type, String target, String detail) {
        try {
            String who = clean(actor, MAX_ACTOR);
            log.append(new AuditEvent(0, clock.instant(), who.isEmpty() ? "?" : who, clean(address, MAX_ACTOR),
                    type, clean(target, MAX_TEXT), clean(detail, MAX_TEXT)));
        } catch (RuntimeException e) {
            LOG.error("Denetim kaydı yazılamadı: {} {} {} — {}", type, clean(actor, MAX_ACTOR), clean(target, MAX_TEXT),
                    clean(detail, MAX_TEXT), e);
        }
    }

    public List<AuditEvent> find(AuditQuery query) {
        return log.find(query);
    }

    /**
     * Metni günlüğe ya da kayda yazılabilir hâle getirir: baştaki ve sondaki boşluklar atılır, denetim
     * karakterleri (satır sonu dahil) boşluğa çevrilir, {@code max} karakteri aşan metin vekil çiftini
     * bölmeden kısaltılıp "…" ile biter.
     */
    public static String clean(String text, int max) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        text.strip().codePoints().forEach(c -> sb.appendCodePoint(Character.isISOControl(c) ? ' ' : c));
        String s = sb.toString();
        if (s.length() <= max) {
            return s;
        }
        int end = Character.isHighSurrogate(s.charAt(max - 2)) ? max - 2 : max - 1;
        return s.substring(0, end) + "…";
    }
}

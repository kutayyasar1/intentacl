package com.intentacl.verification;

import java.time.Instant;
import java.util.Objects;

/**
 * Bir değişikliğin ağdaki doğrulaması (SRS FR-37, FR-38): ajanın gözlemi, aktif kurallardan hesaplanan
 * beklentiyle karşılaştırılır.
 *
 * @param run           kümenin kaçıncı doğrulaması (yeniden doğrulamada artar)
 * @param rule          doğrulanan değişiklik, okunur biçimde
 * @param operation     "ekle" ya da "sil"
 * @param sourceHost    trafiği gönderen host; seçilemediyse boş
 * @param destinationIp hedef adres; seçilemediyse boş
 * @param protocol      icmp, tcp ya da udp; seçilemediyse boş
 * @param port          TCP/UDP portu; ICMP'de {@code null}
 * @param expected      aktif kurallara göre beklenen sonuç
 * @param observed      ajanın gözlemi (erişim var mı); deneme yapılmadıysa {@code null}
 * @param verdict       karşılaştırmanın sonucu
 * @param detail        açıklama
 */
public record VerificationResult(int run, Instant at, String rule, String operation, String sourceHost,
                                 String destinationIp, String protocol, Integer port, Expected expected,
                                 Boolean observed, Verdict verdict, String detail) {

    public VerificationResult {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(verdict, "verdict");
        sourceHost = sourceHost == null ? "" : sourceHost;
        destinationIp = destinationIp == null ? "" : destinationIp;
        protocol = protocol == null ? "" : protocol;
        detail = detail == null ? "" : detail;
    }

    /** Beklenen sonuç. */
    public enum Expected {
        ERISIM_VAR, ERISIM_YOK, BELIRSIZ
    }

    /** Karşılaştırmanın sonucu. */
    public enum Verdict {
        /** Gözlem beklentiye uyuyor. */
        UYUMLU,
        /** Gözlem beklentiye uymuyor: kural ağda istendiği gibi çalışmıyor (SRS FR-39). */
        UYUMSUZ,
        /** Deneme yapılamadı (topolojide uygun host yok, beklenti belirsiz). */
        ATLANDI,
        /** Ajan denemeyi yapamadı. */
        HATA
    }

    public VerificationResult withRun(int newRun) {
        return new VerificationResult(newRun, at, rule, operation, sourceHost, destinationIp, protocol, port, expected,
                observed, verdict, detail);
    }
}

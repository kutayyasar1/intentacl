package com.intentacl.conflict.dataset;

import com.intentacl.conflict.Conflict;

import java.util.ArrayList;
import java.util.List;

/**
 * Bir test vakasının çalıştırılma sonucu.
 *
 * @param testCase        çalıştırılan vaka
 * @param actual          denetleyicinin bulduğu çakışmalar (açıklamalarıyla birlikte)
 * @param missing         beklenip bulunamayan çakışmalar
 * @param unexpected      beklenmeyip bulunan çakışmalar
 * @param oracle          bağımsız doğrulayıcının hesapladığı çakışmalar
 * @param determinismError deterministiklik denetimi başarısızsa açıklaması, değilse {@code null}
 * @param error           denetleyici hata fırlattıysa hata, değilse {@code null}
 * @param durationMicros  denetimin süresi (mikrosaniye)
 */
public record CaseResult(
        ConflictCase testCase,
        List<Conflict> actual,
        List<ExpectedConflict> missing,
        List<ExpectedConflict> unexpected,
        List<ExpectedConflict> oracle,
        String determinismError,
        Throwable error,
        long durationMicros) {

    /** Denetleyici beklenen sonucu tam olarak buldu mu? */
    public boolean detectorMatches() {
        return error == null && missing.isEmpty() && unexpected.isEmpty();
    }

    /** Dosyadaki beklenen sonuç, bağımsız doğrulayıcıyla uyumlu mu? (Test verisinin kendisi doğru mu?) */
    public boolean oracleAgrees() {
        return oracle.equals(testCase.expected().stream().sorted().toList());
    }

    public boolean deterministic() {
        return determinismError == null;
    }

    public boolean passed() {
        return detectorMatches() && oracleAgrees() && deterministic();
    }

    /** Başarısızlık nedenlerinin okunur açıklaması; başarılıysa boş liste. */
    public List<String> problems() {
        List<String> p = new ArrayList<>();
        if (error != null) {
            p.add("Denetleyici hata verdi: " + error);
        }
        if (!missing.isEmpty()) {
            p.add("Denetleyici şu beklenen çakışmaları bulmadı: " + missing);
        }
        if (!unexpected.isEmpty()) {
            p.add("Denetleyici şu beklenmeyen çakışmaları buldu: " + unexpected);
        }
        if (!oracleAgrees()) {
            p.add("Test verisi bağımsız doğrulayıcıyla uyuşmuyor (dosyadaki beklenen sonuç SRS tanımlarına göre "
                    + "yanlış olabilir). Dosyada: " + testCase.expected().stream().sorted().toList()
                    + ", doğrulayıcı: " + oracle);
        }
        if (determinismError != null) {
            p.add("Deterministik değil: " + determinismError);
        }
        return p;
    }

    /** Vaka girdisi ve sonucuyla birlikte ayrıntılı açıklama (hata iletileri ve rapor için). */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append(testCase.id()).append(passed() ? " → GEÇTİ" : " → KALDI").append('\n');
        if (!testCase.description().isEmpty()) {
            sb.append("  Açıklama : ").append(testCase.description()).append('\n');
        }
        testCase.context().activeRules().forEach(r -> sb.append("  Aktif    : ").append(r.describe()).append('\n'));
        testCase.context().candidateRules().forEach(r -> sb.append("  Aday     : ").append(r.describe()).append('\n'));
        testCase.context().protectedFlows().forEach(f -> sb.append("  Korunan  : #").append(f.id()).append(' ')
                .append(f.matchSpace().describe()).append('\n'));
        sb.append("  Beklenen : ").append(testCase.expected().stream().sorted().toList()).append('\n');
        sb.append("  Bulunan  : ").append(actual.stream().map(ExpectedConflict::of).toList()).append('\n');
        for (Conflict c : actual) {
            sb.append("             - ").append(c.description()).append('\n');
        }
        for (String problem : problems()) {
            sb.append("  SORUN    : ").append(problem).append('\n');
        }
        return sb.toString();
    }
}

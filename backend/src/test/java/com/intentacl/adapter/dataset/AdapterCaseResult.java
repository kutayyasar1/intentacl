package com.intentacl.adapter.dataset;

import com.intentacl.adapter.ControllerCall;
import com.intentacl.adapter.ControllerRule;
import com.intentacl.adapter.RyuStubServer.ReceivedRequest;

import java.util.List;

/**
 * Tek bir bağdaştırıcı test vakasının sonucu.
 *
 * @param testCase       çalıştırılan vaka
 * @param actualRequests sahte sunucunun aldığı istekler
 * @param actualRules    işlemin döndürdüğü denetleyici kuralları
 * @param calls          bağdaştırıcının kaydettiği çağrılar (SRS FR-40)
 * @param errorMessage   işlem hata verdiyse hatanın iletisi, yoksa {@code null}
 * @param reachable      işlem hata verdiyse denetleyiciye ulaşılabilmiş miydi
 * @param problems       bulunan uyuşmazlıklar; boşsa vaka geçmiştir
 * @param durationMicros işlemin süresi (mikrosaniye)
 */
public record AdapterCaseResult(
        AdapterCase testCase,
        List<ReceivedRequest> actualRequests,
        List<ControllerRule> actualRules,
        List<ControllerCall> calls,
        String errorMessage,
        boolean reachable,
        List<String> problems,
        long durationMicros) {

    public boolean passed() {
        return problems.isEmpty();
    }

    /** Test başarısız olduğunda basılan açıklama. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        sb.append(testCase().id()).append('\n');
        if (!testCase().description().isEmpty()) {
            sb.append("  ").append(testCase().description()).append('\n');
        }
        sb.append("  işlem: ").append(testCase().operation().name().toLowerCase(java.util.Locale.ROOT)).append('\n');
        for (String problem : problems) {
            sb.append("  - ").append(problem).append('\n');
        }
        sb.append("  gönderilen istekler:\n");
        if (actualRequests.isEmpty()) {
            sb.append("    (yok)\n");
        }
        for (ReceivedRequest r : actualRequests) {
            sb.append("    ").append(r.method()).append(' ').append(r.path())
                    .append(r.body().isBlank() ? "" : " " + r.body()).append('\n');
        }
        sb.append("  kaydedilen çağrılar:\n");
        if (calls.isEmpty()) {
            sb.append("    (yok)\n");
        }
        for (ControllerCall c : calls) {
            sb.append("    ").append(c.describe()).append('\n');
        }
        if (errorMessage != null) {
            sb.append("  hata: ").append(errorMessage).append('\n');
        }
        return sb.toString();
    }
}

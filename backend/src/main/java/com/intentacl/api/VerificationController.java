package com.intentacl.api;

import com.intentacl.audit.AuditEventType;
import com.intentacl.audit.AuditTrail;
import com.intentacl.verification.VerificationResult;
import com.intentacl.verification.VerificationService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Uygulanmış kümelerin ağ doğrulaması (YB-13; SRS FR-37…FR-39).
 *
 * <pre>
 * GET  /api/change-sets/{id}/verification   kümenin son doğrulaması (bütün roller)
 * POST /api/change-sets/{id}/verify         yeniden doğrula (Ağ Uzmanı)
 * </pre>
 * Küme onaylanıp ağa uygulandığında doğrulama kendiliğinden yapılır ({@link ChangeSetController#approve}).
 */
@RestController
@RequestMapping("/api/change-sets/{id}")
public class VerificationController {

    private final VerificationService verification;
    private final AuditTrail audit;

    public VerificationController(VerificationService verification, AuditTrail audit) {
        this.verification = verification;
        this.audit = audit;
    }

    @GetMapping("/verification")
    public VerificationView latest(@PathVariable long id) {
        return VerificationView.of(verification.enabled(), verification.latest(id));
    }

    @PostMapping("/verify")
    public VerificationView verify(@PathVariable long id, Principal user, HttpServletRequest http) {
        List<VerificationResult> results = verification.verify(id);
        audit.record(user.getName(), http.getRemoteAddr(), AuditEventType.DOGRULAMA_YAPILDI, "küme #" + id,
                VerificationView.summary(results));
        return VerificationView.of(true, results);
    }

    /**
     * @param enabled doğrulama ajanı ayarlanmış mı
     * @param failed  uyumsuz ya da hatalı deneme var mı (uzman uyarılır, geri alma önerilir)
     * @param counts  sonuç türüne göre sayılar
     */
    public record VerificationView(boolean enabled, Integer run, Instant at, boolean failed,
                                   Map<String, Integer> counts, List<VerificationResult> results) {

        static VerificationView of(boolean enabled, List<VerificationResult> results) {
            Map<String, Integer> counts = new TreeMap<>();
            results.forEach(r -> counts.merge(r.verdict().name(), 1, Integer::sum));
            return new VerificationView(enabled, results.isEmpty() ? null : results.get(0).run(),
                    results.isEmpty() ? null : results.get(0).at(), VerificationService.failed(results), counts, results);
        }

        /** Denetim kaydı için kısa özet: "doğrulama 2: UYUMLU 3, UYUMSUZ 1". */
        static String summary(List<VerificationResult> results) {
            if (results.isEmpty()) {
                return "doğrulanacak değişiklik yok";
            }
            StringBuilder text = new StringBuilder("doğrulama " + results.get(0).run() + ":");
            of(true, results).counts().forEach((k, v) -> text.append(' ').append(k).append(' ').append(v).append(','));
            text.setLength(text.length() - 1);
            return text.toString();
        }
    }
}

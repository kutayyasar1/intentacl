package com.intentacl.verification;

import java.util.List;

/** Doğrulama sonuçlarının kaydı (SRS FR-38: sonuç değişiklik kümesine eklenir). Yalnızca eklenebilir. */
public interface VerificationStore {

    /**
     * Kümenin yeni bir doğrulamasını kaydeder; doğrulama numarası atomik olarak bir artırılır.
     *
     * @return numarası atanmış sonuçlar
     */
    List<VerificationResult> append(long changeSetId, List<VerificationResult> results);

    /** Kümenin en son doğrulaması; hiç doğrulanmadıysa boş. */
    List<VerificationResult> latest(long changeSetId);
}

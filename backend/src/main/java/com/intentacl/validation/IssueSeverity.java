package com.intentacl.validation;

/** Doğrulama bulgusunun ciddiyeti. */
public enum IssueSeverity {
    /** Hata: çıktı kullanılamaz; LLM'e geri bildirimle yeniden denenir (SRS FR-10). */
    ERROR,
    /** Uyarı: çıktı kullanılabilir, uzmana gösterilir (ör. SRS FR-18). */
    WARNING
}

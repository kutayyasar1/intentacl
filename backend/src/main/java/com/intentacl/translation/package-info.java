/**
 * YB-07 – Çeviri Hizmeti.
 *
 * <p>Niyet metnini doğrulanmış aday kurallara çevirir: istem oluşturma
 * ({@link com.intentacl.translation.PromptTemplate}), LLM çağrısı (YB-06), JSON ayıklama
 * ({@link com.intentacl.translation.JsonExtractor}), şema doğrulaması (YB-08) ve şema hatasında
 * en fazla iki yeniden deneme (SRS FR-10).
 *
 * <p>Her deneme {@link com.intentacl.translation.TranslationAttempt} olarak kaydedilir
 * (SRS FR-13). Niyet belirsizse kural yerine netleştirme sorusu döner (SRS FR-11).
 * Hizmet ağa hiçbir şey yazmaz; ürettiği kurallar çakışma denetimine ve uzman onayına gider.
 */
package com.intentacl.translation;

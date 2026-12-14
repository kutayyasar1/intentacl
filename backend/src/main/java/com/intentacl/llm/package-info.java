/**
 * YB-06 – LLM Sağlayıcı Katmanı.
 *
 * <p>Ortak {@link com.intentacl.llm.LlmProvider} arayüzü arkasında iki sağlayıcı sunar: yerel
 * {@link com.intentacl.llm.OllamaProvider} ve OpenAI uyumlu
 * {@link com.intentacl.llm.OpenAiCompatibleProvider} (SDD Çizelge 3.1). Sağlayıcı, adres ve model
 * {@link com.intentacl.llm.LlmProperties} içindeki ayarlardan gelir; yeni bir model tanımlamak
 * kod değişikliği gerektirmez (SRS FR-08). Sıcaklık varsayılan olarak 0'dır (SRS FR-09).
 *
 * <p>Katman yalnızca istemi gönderip ham metni döndürür. Çıktının ayrıştırılması, doğrulanması ve
 * yeniden denenmesi çeviri hizmetinin (YB-07, {@link com.intentacl.translation}) işidir.
 */
package com.intentacl.llm;

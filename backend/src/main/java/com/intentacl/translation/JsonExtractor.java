package com.intentacl.translation;

import java.util.Optional;

/**
 * LLM'in ham metninden JSON nesnesini ayıklar.
 *
 * <p>Modeller şemaya uyan JSON'u sıkça fazladan metinle sarar: markdown kod çiti
 * (<code>```json</code>), "İşte kurallar:" gibi bir giriş cümlesi ya da sonda bir açıklama.
 * Bu sınıf metnin içindeki ilk dengeli JSON nesnesini bulur; böylece yalnızca biçimsel fazlalık
 * yüzünden yeniden deneme harcanmaz (SRS FR-10).
 *
 * <p>Ayıklama bir <em>kolaylık</em>tır, bir gevşetme değildir: ayıklanan metin yine
 * {@link com.intentacl.validation.IrValidator} tarafından baştan sona doğrulanır. LLM çıktısı
 * güvenilmeyen veri kabul edilir (SDD TK-07).
 */
public final class JsonExtractor {

    private JsonExtractor() {
    }

    /**
     * Metindeki ilk dengeli JSON nesnesini döndürür. Nesne bulunamazsa boş döner.
     *
     * <p>Dize içindeki süslü parantezler ve kaçış karakterleri sayılmaz; bu sayede
     * {@code {"gerekce": "a { b"}} gibi bir yanıt da doğru ayıklanır.
     */
    public static Optional<String> extract(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String text = stripFences(raw).strip();
        int start = text.indexOf('{');
        if (start < 0) {
            return Optional.empty();
        }
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return Optional.of(text.substring(start, i + 1));
                }
            }
        }
        // Parantezler kapanmadı: yanıt yarıda kesilmiş olabilir (token sınırı).
        return Optional.empty();
    }

    /**
     * Markdown kod çitlerini kaldırır. Hem <code>```json</code> hem de yalın <code>```</code>
     * biçimini tanır.
     */
    static String stripFences(String raw) {
        String text = raw.strip();
        if (!text.startsWith("```")) {
            return text;
        }
        int firstNewline = text.indexOf('\n');
        if (firstNewline < 0) {
            return text;
        }
        String body = text.substring(firstNewline + 1);
        int closing = body.lastIndexOf("```");
        return closing < 0 ? body : body.substring(0, closing);
    }
}

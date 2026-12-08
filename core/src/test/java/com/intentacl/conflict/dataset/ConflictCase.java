package com.intentacl.conflict.dataset;

import com.intentacl.conflict.ConflictContext;

import java.util.List;
import java.util.Objects;

/**
 * Test vakası dosyasından okunan tek bir vaka.
 *
 * @param file        vakanın bulunduğu dosyanın adı (ör. "golgeleme.json")
 * @param name        dosya içinde benzersiz vaka adı
 * @param description isteğe bağlı açıklama (boş olabilir)
 * @param context     denetleyiciye verilecek girdi: aktif kurallar, aday kurallar, korunan akışlar
 * @param expected    beklenen çakışmaların tamamı (boşsa hiç çakışma beklenmez)
 */
public record ConflictCase(String file, String name, String description, ConflictContext context,
                           List<ExpectedConflict> expected) {

    public ConflictCase {
        Objects.requireNonNull(file);
        Objects.requireNonNull(name);
        Objects.requireNonNull(description);
        Objects.requireNonNull(context);
        expected = List.copyOf(expected);
    }

    /** Raporlarda ve test adlarında kullanılan kimlik: "dosya.json / vaka-adı". */
    public String id() {
        return file + " / " + name;
    }
}

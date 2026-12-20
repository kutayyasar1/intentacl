-- YB-05 / UI-08: envanterin arayüzden düzenlenen sürümleri. En büyük numaralı sürüm geçerlidir; hiç
-- sürüm yoksa envanter dosyası (datasets/envanter.json) kullanılır. Gövde dosyayla aynı biçimdedir
-- ({"nesneler": [...]}). Yalnızca eklenebilir: eski sürümler değiştirilemez ve silinemez (SRS DB-05).

CREATE TABLE envanter_surumu (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    zaman   TEXT    NOT NULL,
    yapan   TEXT    NOT NULL CHECK (length(yapan) BETWEEN 1 AND 100),
    ozet    TEXT    NOT NULL,
    govde   TEXT    NOT NULL CHECK (json_valid(govde))
) STRICT;

CREATE TRIGGER envanter_surumu_degistirilemez BEFORE UPDATE ON envanter_surumu
BEGIN
    SELECT RAISE(ABORT, 'envanter_surumu satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER envanter_surumu_silinemez BEFORE DELETE ON envanter_surumu
BEGIN
    SELECT RAISE(ABORT, 'envanter_surumu satırları silinemez (SRS DB-05)');
END;

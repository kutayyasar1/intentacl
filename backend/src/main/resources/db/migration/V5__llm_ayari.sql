-- UI-10 / FR-08: model ayarlarının arayüzden kaydedilen sürümleri. En büyük numaralı sürüm geçerlidir;
-- hiç sürüm yoksa application.properties kullanılır. Sağlayıcı ve adres dosyadan gelir: API anahtarı o adrese
-- gönderildiği için arayüzden değiştirilemez. saglayici, kaydın hangi sağlayıcı için yapıldığını tutar; dosyadaki
-- sağlayıcı sonradan değiştirilirse eski kayıt uygulanmaz. Yalnızca eklenebilir (SRS DB-05).

CREATE TABLE llm_ayari (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    zaman           TEXT    NOT NULL,
    yapan           TEXT    NOT NULL CHECK (length(yapan) BETWEEN 1 AND 100),
    saglayici       TEXT    NOT NULL CHECK (saglayici IN ('ollama', 'openai')),
    model           TEXT    NOT NULL CHECK (length(model) BETWEEN 1 AND 100),
    sicaklik        REAL    NOT NULL CHECK (sicaklik BETWEEN 0 AND 2),
    yeniden_deneme  INTEGER NOT NULL CHECK (yeniden_deneme BETWEEN 0 AND 5),
    zaman_asimi_sn  INTEGER NOT NULL CHECK (zaman_asimi_sn BETWEEN 1 AND 600)
) STRICT;

CREATE TRIGGER llm_ayari_degistirilemez BEFORE UPDATE ON llm_ayari
BEGIN
    SELECT RAISE(ABORT, 'llm_ayari satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER llm_ayari_silinemez BEFORE DELETE ON llm_ayari
BEGIN
    SELECT RAISE(ABORT, 'llm_ayari satırları silinemez (SRS DB-05)');
END;

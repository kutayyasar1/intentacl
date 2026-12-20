-- SRS FR-37, FR-38: uygulanan kümelerin ağ doğrulaması. Doğrulama ajanı (YB-14) Mininet'te test trafiği
-- gönderir; gözlem, aktif kurallardan hesaplanan beklentiyle karşılaştırılır. Bir küme birden çok kez
-- doğrulanabilir (kosu). Yalnızca eklenebilir (SRS DB-05).

CREATE TABLE dogrulama_sonucu (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    kume_id      INTEGER NOT NULL REFERENCES degisiklik_kumesi (id),
    kosu         INTEGER NOT NULL CHECK (kosu >= 1),
    zaman        TEXT    NOT NULL,
    kural        TEXT    NOT NULL,
    islem        TEXT    NOT NULL CHECK (islem IN ('ekle', 'sil')),
    kaynak_host  TEXT    NOT NULL,
    hedef_ip     TEXT    NOT NULL,
    protokol     TEXT    NOT NULL,
    port         INTEGER CHECK (port IS NULL OR port BETWEEN 1 AND 65535),
    beklenen     TEXT    NOT NULL CHECK (beklenen IN ('ERISIM_VAR', 'ERISIM_YOK', 'BELIRSIZ')),
    gozlenen     INTEGER CHECK (gozlenen IS NULL OR gozlenen IN (0, 1)),
    sonuc        TEXT    NOT NULL CHECK (sonuc IN ('UYUMLU', 'UYUMSUZ', 'ATLANDI', 'HATA')),
    aciklama     TEXT    NOT NULL
) STRICT;

CREATE INDEX dogrulama_sonucu_kume ON dogrulama_sonucu (kume_id, kosu);

CREATE TRIGGER dogrulama_sonucu_degistirilemez BEFORE UPDATE ON dogrulama_sonucu
BEGIN
    SELECT RAISE(ABORT, 'dogrulama_sonucu satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER dogrulama_sonucu_silinemez BEFORE DELETE ON dogrulama_sonucu
BEGIN
    SELECT RAISE(ABORT, 'dogrulama_sonucu satırları silinemez (SRS DB-05)');
END;

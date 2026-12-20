-- SRS FR-41, Çizelge 2.23: denetleyiciye yapılan yazma çağrıları (kural ekleme/silme, modül açma) ve başarısız
-- çağrılar. Başarılı okumalar (kural listesi) çok sık olduğu için yalnızca günlüğe yazılır. kume_id, çağrının
-- hangi değişiklik kümesinin onayı sırasında yapıldığını gösterir (geri alma dahil); küme dışı çağrılarda boştur.
-- Yalnızca eklenebilir (SRS DB-05).

CREATE TABLE uygulama_kaydi (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    zaman        TEXT    NOT NULL,
    kume_id      INTEGER REFERENCES degisiklik_kumesi (id),
    denetleyici  TEXT    NOT NULL,
    anahtar      TEXT    NOT NULL,
    yontem       TEXT    NOT NULL,
    yol          TEXT    NOT NULL,
    istek        TEXT    NOT NULL,
    http_durum   INTEGER NOT NULL,
    yanit        TEXT    NOT NULL,
    basarili_mi  INTEGER NOT NULL CHECK (basarili_mi IN (0, 1)),
    aciklama     TEXT    NOT NULL,
    sure_ms      INTEGER NOT NULL
) STRICT;

CREATE INDEX uygulama_kaydi_kume ON uygulama_kaydi (kume_id, id);

CREATE TRIGGER uygulama_kaydi_degistirilemez BEFORE UPDATE ON uygulama_kaydi
BEGIN
    SELECT RAISE(ABORT, 'uygulama_kaydi satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER uygulama_kaydi_silinemez BEFORE DELETE ON uygulama_kaydi
BEGIN
    SELECT RAISE(ABORT, 'uygulama_kaydi satırları silinemez (SRS DB-05)');
END;

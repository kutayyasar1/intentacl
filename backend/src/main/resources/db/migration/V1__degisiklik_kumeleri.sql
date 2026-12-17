-- YB-17: değişiklik kümeleri ve durum geçmişi (SRS Çizelge 2.23: degisiklik_kumesi, denetim izi).
-- Veritabanı SQLite'tır (SRS 2.4: geliştirme ortamında SQLite). STRICT tablolar sütun türlerini zorlar.
--
-- Kümenin sorgulanan alanları ayrı sütunlardadır; kümenin tamamı (çeviri denemeleri, aday kurallar,
-- çakışma raporu, karar, uygulama kaydı) govde sütununda JSON olarak durur. bicim_surumu, JSON'un
-- hangi biçimde yazıldığını söyler.
--
-- Zamanlar UTC ve ISO-8601 metnidir, nanosaniyeye kadar (ör. 2026-12-17T16:05:00.843795Z; SRS DB-03).
-- AUTOINCREMENT: verilmiş en büyük kimlik yeniden kullanılmaz (satırlar silinemediği için kimlikler
-- boşluksuz ilerler; yalnızca geri alınan bir ekleme kimliğini bir sonrakine bırakır).

CREATE TABLE degisiklik_kumesi (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    durum             TEXT    NOT NULL CHECK (length(durum) BETWEEN 1 AND 32),
    giren             TEXT    NOT NULL CHECK (length(giren) BETWEEN 1 AND 100),
    olusturma_zamani  TEXT    NOT NULL,
    guncelleme_zamani TEXT    NOT NULL,
    niyet             TEXT    NOT NULL CHECK (length(niyet) BETWEEN 1 AND 1000),
    bicim_surumu      INTEGER NOT NULL,
    govde             TEXT    NOT NULL
) STRICT;

CREATE INDEX degisiklik_kumesi_durum_idx ON degisiklik_kumesi (durum);

-- Durum geçmişi: küme ilk kaydedildiğinde ve durumu her değiştiğinde bir satır. Satırlar
-- güncellenmez ve silinmez (SRS DB-05); tetikleyiciler bunu veritabanı düzeyinde de zorlar.
CREATE TABLE durum_gecmisi (
    id                   INTEGER PRIMARY KEY AUTOINCREMENT,
    degisiklik_kumesi_id INTEGER NOT NULL REFERENCES degisiklik_kumesi (id),
    durum                TEXT    NOT NULL,
    yapan                TEXT    NOT NULL,
    zaman                TEXT    NOT NULL,
    aciklama             TEXT    NOT NULL
) STRICT;

CREATE INDEX durum_gecmisi_kume_idx ON durum_gecmisi (degisiklik_kumesi_id);

CREATE TRIGGER durum_gecmisi_degistirilemez BEFORE UPDATE ON durum_gecmisi
BEGIN
    SELECT RAISE(ABORT, 'durum_gecmisi satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER durum_gecmisi_silinemez BEFORE DELETE ON durum_gecmisi
BEGIN
    SELECT RAISE(ABORT, 'durum_gecmisi satırları silinemez (SRS DB-05)');
END;

CREATE TRIGGER degisiklik_kumesi_silinemez BEFORE DELETE ON degisiklik_kumesi
BEGIN
    SELECT RAISE(ABORT, 'degisiklik_kumesi satırları silinemez (SRS DB-05)');
END;

-- YB-03: kullanıcılar ve rolleri (SRS FR-48, FR-49, NFR-SEC-01).
-- Parola bcrypt özetiyle saklanır; düz parola hiçbir yerde tutulmaz. Roller virgülle ayrılmış
-- adlardır (TALEP_EDEN, AG_UZMANI, YONETICI). Kullanıcılar silinmez, devre dışı bırakılır (SRS DB-05).

CREATE TABLE kullanici (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    kullanici_adi     TEXT    NOT NULL UNIQUE CHECK (length(kullanici_adi) BETWEEN 3 AND 32),
    parola_ozeti      TEXT    NOT NULL CHECK (parola_ozeti LIKE '$2%'),
    roller            TEXT    NOT NULL CHECK (length(roller) > 0),
    etkin             INTEGER NOT NULL CHECK (etkin IN (0, 1)),
    olusturma_zamani  TEXT    NOT NULL,
    guncelleme_zamani TEXT    NOT NULL
) STRICT;

CREATE TRIGGER kullanici_silinemez BEFORE DELETE ON kullanici
BEGIN
    SELECT RAISE(ABORT, 'kullanici satırları silinemez; devre dışı bırakın (SRS DB-05)');
END;

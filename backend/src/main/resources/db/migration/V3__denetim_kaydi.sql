-- YB-15: denetim kaydı (SRS FR-41, NFR-SEC-05). Kim, ne zaman, nereden, ne yaptı.
-- Yalnızca eklenebilir: satırlar değiştirilemez ve silinemez (SRS DB-05). Parola ya da belirteç
-- hiçbir alanda tutulmaz. Zaman UTC, ISO-8601 (SRS DB-03).

CREATE TABLE denetim_kaydi (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    zaman   TEXT    NOT NULL,
    yapan   TEXT    NOT NULL CHECK (length(yapan) BETWEEN 1 AND 100),
    adres   TEXT    NOT NULL,
    olay    TEXT    NOT NULL CHECK (length(olay) > 0),
    hedef   TEXT    NOT NULL,
    ayrinti TEXT    NOT NULL
) STRICT;

CREATE INDEX denetim_kaydi_olay_idx ON denetim_kaydi (olay);
CREATE INDEX denetim_kaydi_yapan_idx ON denetim_kaydi (yapan);

CREATE TRIGGER denetim_kaydi_degistirilemez BEFORE UPDATE ON denetim_kaydi
BEGIN
    SELECT RAISE(ABORT, 'denetim_kaydi satırları değiştirilemez (SRS DB-05)');
END;

CREATE TRIGGER denetim_kaydi_silinemez BEFORE DELETE ON denetim_kaydi
BEGIN
    SELECT RAISE(ABORT, 'denetim_kaydi satırları silinemez (SRS DB-05)');
END;

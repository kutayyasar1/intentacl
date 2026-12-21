package com.intentacl.audit;

/** Denetim kaydındaki olay türleri ve arayüzde gösterilen Türkçe adları. */
public enum AuditEventType {
    OTURUM_ACILDI("Oturum açıldı"),
    OTURUM_ACILAMADI("Oturum açılamadı"),
    OTURUM_KAPATILDI("Oturum kapatıldı"),
    ILK_YONETICI_OLUSTURULDU("İlk yönetici oluşturuldu"),
    KULLANICI_OLUSTURULDU("Kullanıcı oluşturuldu"),
    ROLLER_DEGISTI("Roller değişti"),
    KULLANICI_ETKINLESTIRILDI("Kullanıcı etkinleştirildi"),
    KULLANICI_DEVRE_DISI("Kullanıcı devre dışı bırakıldı"),
    PAROLA_DEGISTIRILDI("Kendi parolasını değiştirdi"),
    PAROLA_BELIRLENDI("Parola yönetici tarafından belirlendi"),
    DENEY_BASLATILDI("Deney başlatıldı"),
    DENEY_DURDURULDU("Deney durduruldu"),
    AYARLAR_DEGISTI("Ayarlar değişti"),
    ENVANTER_DEGISTI("Envanter değişti"),
    YEDEK_ALINDI("Veritabanı yedeklendi"),
    NIYET_GIRILDI("Niyet girildi"),
    KUME_ONAYLANDI("Küme onaylandı"),
    KUME_REDDEDILDI("Küme reddedildi"),
    DUZELTME_ISTENDI("Düzeltme istendi"),
    DOGRULAMA_YAPILDI("Ağ doğrulaması yapıldı"),
    GERI_ALMA_ISTENDI("Geri alma istendi"),
    KALDIRMA_ISTENDI("Ağdaki kuralın kaldırılması istendi"),
    YETKISIZ_ISTEK("Yetkisiz istek");

    private final String label;

    AuditEventType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

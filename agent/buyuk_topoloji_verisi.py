"""Büyük (kampüs) deneme topolojisinin verisi.

Mininet'e bağlı değildir; böylece envanter üretimi ve birim testleri Windows'ta da bu dosyayı okuyabilir.
Topolojinin kendisi ``intentacl_topo_buyuk.py``'dedir.

Yapı: bir çekirdek (s1), iki dağıtım (s2, s3) ve altı erişim anahtarı (s4–s9); ağaç biçiminde, döngüsüz
(STP gerekmez). Bütün hostlara /16 maske verilir, yani hepsi aynı L2 ağındadır; bir paket kaynaktan hedefe
giderken en çok beş anahtardan geçer (erişim → dağıtım → çekirdek → dağıtım → erişim) ve güvenlik duvarı
kuralları her anahtarda uygulanır.

Küçük topolojinin beş hostu (guest1, guest2, web, acct, mgmt) aynı ad ve adresle buradadır; mevcut envanter
ve veri kümeleri bu topolojide de geçerlidir.
"""

# Anahtar -> bağlı olduğu üst anahtar (çekirdek için None). dpid, addaki sayıdır (s1 = 0000000000000001).
SWITCHES = {
    "s1": None,   # çekirdek
    "s2": "s1",   # dağıtım: ofis, laboratuvar, finans
    "s3": "s1",   # dağıtım: DMZ, veri merkezi, yönetim
    "s4": "s2",   # erişim: personel ve insan kaynakları katı
    "s5": "s2",   # erişim: misafir Wi-Fi ve öğrenci laboratuvarı
    "s6": "s2",   # erişim: finans
    "s7": "s3",   # erişim: DMZ (sunucu ağı)
    "s8": "s3",   # erişim: veri merkezi
    "s9": "s3",   # erişim: yönetim, yazılım geliştirme, bina otomasyonu
}

# Host adı -> (adres/maske, bağlı olduğu erişim anahtarı, açıklama)
HOSTS = {
    # s4: personel (staff_net 10.0.4.0/24) ve insan kaynakları (10.0.6.0/24)
    "staff1": ("10.0.4.11/16", "s4", "personel bilgisayarı"),
    "staff2": ("10.0.4.12/16", "s4", "personel bilgisayarı"),
    "staff3": ("10.0.4.13/16", "s4", "personel bilgisayarı"),
    "hr1":    ("10.0.6.11/16", "s4", "insan kaynakları bilgisayarı"),
    "hr2":    ("10.0.6.12/16", "s4", "insan kaynakları bilgisayarı"),
    # s5: misafir Wi-Fi (guest_net 10.0.3.0/24) ve öğrenci laboratuvarı (lab_net 10.0.5.0/24)
    "guest1": ("10.0.3.15/16", "s5", "misafir cihazı"),
    "guest2": ("10.0.3.16/16", "s5", "misafir cihazı"),
    "lab1":   ("10.0.5.11/16", "s5", "laboratuvar bilgisayarı"),
    "lab2":   ("10.0.5.12/16", "s5", "laboratuvar bilgisayarı"),
    "lab3":   ("10.0.5.13/16", "s5", "laboratuvar bilgisayarı"),
    # s6: finans ağı (10.0.7.0/24) ve muhasebe/veritabanı sunucuları (10.0.2.0/24)
    "fin1":   ("10.0.7.11/16", "s6", "finans bölümü bilgisayarı"),
    "fin2":   ("10.0.7.12/16", "s6", "finans bölümü bilgisayarı"),
    "acct":   ("10.0.2.10/16", "s6", "muhasebe sunucusu (accounting)"),
    "db":     ("10.0.2.20/16", "s6", "ana veritabanı sunucusu (db_server)"),
    # s7: DMZ (server_net 10.0.1.0/24)
    "web":    ("10.0.1.10/16", "s7", "web sunucusu (80 ve 443'te HTTP dinler)"),
    "file":   ("10.0.1.20/16", "s7", "dosya sunucusu (file_server)"),
    "mail":   ("10.0.1.30/16", "s7", "e-posta sunucusu (mail_server)"),
    "proxy":  ("10.0.1.40/16", "s7", "web vekil sunucusu"),
    "dns":    ("10.0.1.53/16", "s7", "iç DNS sunucusu"),
    # s8: veri merkezi (10.0.20.0/24)
    "backup":  ("10.0.20.10/16", "s8", "yedekleme sunucusu"),
    "monitor": ("10.0.20.20/16", "s8", "izleme sunucusu"),
    "ldap":    ("10.0.20.30/16", "s8", "dizin (LDAP) sunucusu"),
    "git":     ("10.0.20.40/16", "s8", "kaynak kod deposu"),
    "ci":      ("10.0.20.50/16", "s8", "sürekli tümleştirme sunucusu"),
    # s9: yönetim (mgmt_net 10.0.9.0/24), yazılım geliştirme (10.0.8.0/24), bina otomasyonu (10.0.10.0/24)
    "mgmt":   ("10.0.9.10/16", "s9", "ağ yöneticisi bilgisayarı"),
    "mgmt2":  ("10.0.9.11/16", "s9", "ağ yöneticisi bilgisayarı"),
    "dev1":   ("10.0.8.11/16", "s9", "yazılım geliştirici bilgisayarı"),
    "dev2":   ("10.0.8.12/16", "s9", "yazılım geliştirici bilgisayarı"),
    "bms1":   ("10.0.10.11/16", "s9", "bina otomasyon denetleyicisi"),
    "bms2":   ("10.0.10.12/16", "s9", "bina otomasyon denetleyicisi"),
}


def host_addresses():
    """Ajanın beklediği biçim: host adı -> adres/maske."""
    return {name: address for name, (address, _switch, _desc) in HOSTS.items()}


def path(source, destination):
    """İki host arasındaki anahtar yolu (ağaç olduğu için tektir)."""
    def up(switch):
        chain = [switch]
        while SWITCHES[chain[-1]] is not None:
            chain.append(SWITCHES[chain[-1]])
        return chain

    a, b = up(HOSTS[source][1]), up(HOSTS[destination][1])
    common = next(s for s in a if s in b)
    return a[:a.index(common) + 1] + list(reversed(b[:b.index(common)]))

# Çakışma denetleyicisi test vakaları (SRS NFR-REL-01, NFR-REL-02)

Bu klasördeki her `.json` dosyası, çakışma denetleyicisine (YB-09) verilecek girdileri ve beklenen sonuçları içerir.
Dosyaları `core` modülündeki test motoru okur ve çalıştırır. Yeni bir test eklemek için Java kodu yazmak gerekmez;
bir dosyaya vaka eklemek ya da yeni bir `.json` dosyası oluşturmak yeterlidir.

## Çalıştırma

Proje kökünde:

```powershell
.\mvnw.cmd -pl core test -Dtest=ConflictDatasetTest
```

Her dosya JUnit'te bir grup, her vaka ayrı bir test olarak görünür. Çalıştırma sonunda:

- konsola tür bazında bir özet yazılır,
- `core/target/cakisma-raporu/rapor.md` (okunur rapor) ve `rapor.json` (makinece okunur rapor) oluşturulur.

## Her vaka neye göre denetlenir?

1. **Doğruluk:** Denetleyicinin bulduğu çakışmalar `beklenen` listesiyle birebir aynı olmalı (tür, ciddiyet, iki kimlik).
   Eksik çakışma da fazladan çakışma da hatadır.
2. **Test verisinin doğruluğu:** `beklenen` listesi, denetleyiciden bağımsız yazılmış doğrulayıcının
   (`SemanticOracle`) sonucuyla aynı olmalı. Doğrulayıcı, kuralların eşleştiği paketleri tek tek hesaplar ve
   SRS Çizelge 2.9'daki tanımları doğrudan uygular. Böylece yanlış yazılmış bir beklenen sonuç da yakalanır.
3. **Deterministiklik (NFR-REL-01):** Aynı girdi tekrar çalıştırıldığında ve aktif kuralların, aday kuralların ve
   korunan akışların sırası ters çevrildiğinde sonuç değişmemeli.

## Dosyalar

| Dosya | İçerik |
|---|---|
| `srs-ornekleri.json` | SRS Çizelge 3.1'in 5 satırı ve SRS 3.1 / 3.3 senaryoları |
| `ozel-durumlar.json` | Elle yazılmış sınır durumları: port/önek sınırları, protokol ilişkileri, aynı öncelik, araya giren kural, aday-aday karşılaştırması, birden fazla çakışma, korunan akışlar, bilinen sınırlar |
| `sentetik-*.json` | Her çakışma türünden 25, çakışmasız 50 sentetik vaka. Elle düzenlemeyin (aşağıya bakın) |

NFR-REL-02, her türden en az 20 vaka ister. Bu koşul `ConflictDatasetTest` içinde ayrıca denetlenir.

## Biçim (bicim_surumu 1)

```json
{
  "bicim_surumu": 1,
  "aciklama": "Dosyanın açıklaması (isteğe bağlı)",
  "vakalar": [
    {
      "ad": "dosyada-benzersiz-bir-ad",
      "aciklama": "İsteğe bağlı açıklama",
      "aktif_kurallar": [
        {"id": "a1", "oncelik": 2000, "eylem": "ret", "kaynak": "10.0.3.0/24", "hedef": "any", "protokol": "any", "hedef_port": "any"}
      ],
      "aday_kurallar": [
        {"id": "c1", "oncelik": 1500, "eylem": "izin", "kaynak": "10.0.3.15/32", "hedef": "10.0.1.10/32", "protokol": "tcp", "hedef_port": "443"}
      ],
      "korunan_akislar": [
        {"id": "pf1", "ad": "Yönetim ağından denetleyiciye erişim", "kaynak": "10.0.9.0/24", "hedef": "10.0.0.254/32", "protokol": "tcp", "hedef_port": "8080"}
      ],
      "beklenen": [
        {"tur": "SHADOWING", "ciddiyet": "BLOCKING", "aday": "c1", "diger": "a1"}
      ]
    }
  ]
}
```

| Alan | Zorunlu | Açıklama |
|---|:---:|---|
| `aktif_kurallar` | hayır | Ağda zaten bulunan kurallar. Öncelik 1, varsayılan politika kuralıdır ve denetime katılmaz |
| `aday_kurallar` | evet | Eklenmek istenen kurallar (en az bir tane) |
| `korunan_akislar` | hayır | Engellenmemesi gereken trafik (SRS FR-24) |
| `beklenen` | evet | Beklenen çakışmaların tamamı. Boş liste (`[]`) "hiç çakışma beklenmez" demektir |

Kural alanları: `oncelik` 1–65533, `eylem` izin/ret, `kaynak`/`hedef` CIDR veya "any",
`protokol` tcp/udp/icmp/any, `hedef_port` port, aralık ("80-443") veya "any" (icmp ve any için yalnızca "any").
Envanter adları (ör. `guest_net`) burada kullanılmaz; denetleyici adlar çözüldükten sonraki CIDR değerleriyle çalışır.

`beklenen` alanları:

- `tur`: `DIRECT_CONTRADICTION` (doğrudan çelişki), `SHADOWING` (gölgeleme), `PROTECTED_FLOW_VIOLATION` (korunan akış ihlali),
  `REDUNDANCY` (gereksizlik), `CORRELATION` (korelasyon), `GENERALIZATION` (genelleme)
- `ciddiyet`: `BLOCKING` (engelleyici), `WARNING` (uyarı), `INFO` (bilgi)
- `aday`: çakışmayı oluşturan aday kuralın kimliği
- `diger`: karşılaştırılan kuralın veya korunan akışın kimliği. İki aday kural çakışıyorsa, kimliği alfabetik
  olarak önce gelen aday `aday`, diğeri `diger` olur; adayların listedeki sırası önemli değildir.

Okuyucu katıdır: bilinmeyen alan, eksik zorunlu alan, yinelenen kimlik ya da vakada olmayan bir kimliğe başvuru,
hangi dosyanın hangi vakasında olduğunu söyleyen bir hata verir.

## Sentetik vakaları yeniden üretme

`sentetik-*.json` dosyaları, `SyntheticCaseGenerator` ile sabit bir tohumdan (2026) üretilir. Beklenen tür, kuralların
nasıl kurulduğundan gelir (ör. gölgeleme için aday kural, mevcut kuralın alt kümesi olarak türetilir); denetleyici
kullanılmaz. Üretici değişirse proje kökünde:

```powershell
.\mvnw.cmd -pl core test -Dtest=SyntheticDatasetExporter -Dcakisma.uret=true
```

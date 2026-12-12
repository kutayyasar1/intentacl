# Test kanıtları (STD için ham veri)

Bu dosya **STD'nin kendisi değildir.** STD yazılırken kullanılacak, ölçülmüş sayıları ve kanıt
dosyalarının yerlerini bir arada tutar. Bütün sayılar 12.12.2026'da çalıştırılan `clean verify` ve
sanal makinede yapılan ölçümlerden gelir; hiçbiri tahmin değildir.

Yeniden üretme: `.\mvnw.cmd clean verify` (bütün testler ve kapsam) — sanal makine gerektirmez.
Sanal makine gerektiren ölçümler 7. maddede ayrıca belirtilmiştir.

## 1. Genel özet

| Ölçüt | Değer |
|---|---|
| Toplam otomatik test | **385** |
| Kalan (başarısız) | **0** |
| Atlanan | 4 (sanal makine adresi verilmediğinde atlanan sınamalar) |
| Dosya tabanlı test vakası | **267** (233 çakışma + 34 bağdaştırıcı) |
| Elle yürütülen ağ denetimi | **20** (14 işlevsel + 6 negatif) |
| Kapsam eşiği | %80 satır ve dal, `verify` aşamasında **zorunlu** (SRS NFR-MNT-05) |

**Sayım notu:** Dosya tabanlı 267 vaka ve 3 entegrasyon sınaması, JUnit dinamik testleri olarak
385 sayısının **içinde** yer alır; bu satırlar toplanmamalıdır. Otomatik sayımın dışında kalan
yalnızca elle yürütülen 20 ağ denetimidir — ayrı denetim toplamı 405'tir.

## 2. Birim bazında test sayısı ve kapsam

| Birim | Test | Satır kapsamı | Dal kapsamı |
|---|---:|---:|---:|
| YB-09 Çakışma Denetleyicisi | 262 | %97,6 | %92,6 |
| YB-12 Denetleyici Bağdaştırıcıları | 80 (3 atlanan) | %95,8 | %87,4 |
| YB-08 Şema ve Anlam Doğrulayıcı | 21 | %97,8 | %83,2 |
| Kural modeli (YB-09/YB-12 altyapısı) | 12 | %96,1 | %87,3 |
| YB-05 Bağlam ve Envanter | 4 | %88,8 | %81,0 |
| YB-18 Yapılandırma | 3 | %87,5 | — |
| Deneme araçları (test aracı) | 2 (1 atlanan) | — | — |
| Uygulama giriş noktası | 1 | %33,3 | — |

Kapsam kapısı `rule`, `conflict`, `validation` ve `adapter` paketlerinde uygulanır; eşiğin altına
düşerse derleme başarısız olur. Kanıt: `core/target/site/jacoco/index.html`,
`backend/target/site/jacoco/index.html`.

**Not:** YB-05'in test sayısı (4) diğerlerine göre düşüktür; birim yalnızca kısmen
gerçekleştirildiği için (ad çözümleme var, LLM bağlamı yok) test kümesi de kısmidir.

## 3. Çakışma denetleyicisi veri kümesi (YB-09)

233 vakanın 233'ü geçti. Toplam denetim süresi 25,88 ms.
Kanıt: `core/target/cakisma-raporu/rapor.md` ve `rapor.json`.

| Çakışma türü | Vaka | Geçen | SRS NFR-REL-02 (≥20) |
|---|---:|---:|:---:|
| Doğrudan çelişki | 31 | 31 | ✔ |
| Gölgeleme | 30 | 30 | ✔ |
| Gereksizlik | 30 | 30 | ✔ |
| Genelleme | 30 | 30 | ✔ |
| Korunan akış ihlali | 28 | 28 | ✔ |
| Korelasyon | 27 | 27 | ✔ |
| Çakışma yok (negatif) | 59 | 59 | ✔ |

Her vaka üç yönden denetlenir: denetleyici beklenen sonucu buldu mu, dosyadaki beklenen sonuç
**bağımsız bir doğrulayıcıyla** aynı mı, sonuç deterministik mi (SRS NFR-REL-01). İkinci denetim
önemlidir: beklenen çıktılar test edilen algoritmayla üretilmemiştir, yani test kendi kendini
onaylamaz.

## 4. Bağdaştırıcı veri kümesi (YB-12)

34 vakanın 34'ü geçti, 42 REST çağrısı kaydedildi, toplam 626,72 ms.
Kanıt: `backend/target/bagdastirici-raporu/rapor.md` ve `rapor.json`.

| İşlem | Vaka | Geçen |
|---|---:|---:|
| Modül etkinleştirme | 6 | 6 |
| Hazırlık | 2 | 2 |
| Listeleme | 11 | 11 |
| Kural ekleme | 12 | 12 |
| Kural silme | 3 | 3 |

Her vaka beş yönden denetlenir: gönderilen isteklerin yöntemi, yolu, gövdesi **ve alan sırası**
(SRS NFR-REL-01), dönen kurallar, beklenen sonuç ve hata iletisi, her istek için bir çağrı kaydı
(SRS FR-40), ve vakadaki hazır yanıtların tamamının kullanılmış olması.

Vakalardaki yanıtlar `docs/ryu-deneme-notlari.md` 6. bölümünde gerçek Ryu'dan kaydedilmiş
çıktılardır. **Dört vaka kurgudur** ve dosyada "KURGU" etiketiyle işaretlidir: Ryu 4.34'te
gözlenmeyen ama başka gerçekleştirmelerde olabilecek yanıtları sınarlar. STD'de ölçülmüş ile
kurgulanmış vakalar birbirine karıştırılmamalıdır.

## 5. Gerçek denetleyiciye karşı entegrasyon sınamaları (YB-12)

10.12.2026, sanal makinede Ryu 4.34 çalışırken, 3 sınamanın 3'ü geçti:

| Sınama | Doğruladığı |
|---|---|
| Hazırlık yinelenebilir | Modül etkinleştirme ve varsayılan politika kuralı; ikinci çağrıda kural yeniden eklenmiyor (SDD Çizelge 4.2) |
| Uygula–listele–sil | SRS 3.1'deki iki kural uygulandı, denetleyiciden geri okundu, içerik anahtarıyla eşleşti, ters sırada silindi |
| Olmayan kuralı silme | Hata olarak bildiriliyor (Ryu bu durumda HTTP 200 içinde `result: failure` döner) |

Çalıştırma: `.\mvnw.cmd -pl backend -am test -Dtest=RyuIntegrationTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"`

## 6. Ağ üzerinde elle yürütülen denetimler

12.12.2026, Ryu + Mininet çalışırken. Ayrıntılı tablolar: `docs/ryu-deneme-notlari.md` 7. bölüm.

| Grup | Denetim | Geçen |
|---|---:|---:|
| 7.1 Temel (modül kapalı/açık/varsayılan kural) | 3 | 3 |
| 7.2 Kurallar uygulandıktan sonra | 7 | 7 |
| 7.3 Ret kuralları kaldırıldıktan sonra | 4 | 4 |
| 7.4 Negatif (hatalı girdi, engelleyici çakışma, erişilemezlik) | 6 | 6 |
| **Toplam** | **20** | **20** |

7.2 ile 7.3 karşılaştırmalıdır: aynı komutlar, tek değişken kuralın ağda olup olmaması. 7.4'te
altı hatalı senaryonun hiçbirinde denetleyiciye kural yazılmamıştır.

## 7. Sanal makine gerektiren ölçümler

5. ve 6. maddedeki ölçümler sanal makinede Ryu ve Mininet çalışırken yapılmıştır. Ortam ayrıntıları
(sürümler, kurulum adımları, port yönlendirmesi) `docs/ryu-deneme-notlari.md` 2. bölümdedir.
Bu ölçümler dışındaki her şey sanal makine olmadan yeniden üretilebilir.

## 8. Test sırasında bulunan ve düzeltilen hatalar

| # | Hata | Nerede | Durum |
|---|---|---|---|
| 1 | Çok anahtarlı ağda bir anahtarda hata çıkınca öncekilere yazılmış kural ağda kalıyordu | YB-12 | Düzeltildi: başarılı olanlar geri alınıyor |
| 2 | Hazırlık ikinci çağrıda hata veriyordu (modül zaten açıkken) | YB-12 | Düzeltildi: yinelenebilir |
| 3 | Denetleyiciye bağlı anahtar yokken işlem sessizce başarılı sayılıyordu | YB-12 | Düzeltildi: açık hata iletisi |
| 4 | Gereksizlik denetiminde öncelik sınırları dışlayıcı alınmıştı | YB-09 | Düzeltildi |
| 5 | Aday–aday çiftlerinde rol sırası tutarsızdı | YB-09 | Düzeltildi |

1–3 bağdaştırıcı yazılırken ve gerçek Ryu'ya karşı ilk koşuda bulundu; 4–5 çakışma denetleyicisinin
veri kümesi genişletilirken bulundu. Hepsinin ardından ilgili test vakaları eklendi.

## 9. Kapsam dışı — test yürütmesi yapılamayan gereksinimler

Bunlar STD'de **açıkça** kapsam dışı bildirilmelidir; gizlenmesi belgenin güvenilirliğini düşürür.

| Konu | Sebep |
|---|---|
| FR-42…FR-47, YB-16 (model karşılaştırma) | Çeviri test kümesinin niyet cümleleri üretilmedi; çeviri hizmeti (YB-07) gerçekleştirilmediği için yürütme yapılamaz. 100 vakanın **beklenen çıktıları hazırdır** (`datasets/ceviri/beklenen-v1.json`) |
| SW-02 (ikinci denetleyici bağdaştırıcısı) | Arayüz (SW-01) tanımlı ve Ryu ile gerçekleştirildi; ONOS gerçekleştirmesi yapılmadı |
| YB-01, 02, 03, 04, 06, 07, 10, 11, 13, 14, 15, 16, 17 | Gerçekleştirilmedi; test tasarımı yapılabilir, yürütme yapılamaz |
| YB-05'in LLM bağlamı kısmı | Gerçekleştirilmedi (ad çözümleme kısmı test edildi) |
| NFR-SEC-* (kimlik doğrulama, yetkilendirme) | YB-03 gerçekleştirilmedi |
| NFR-PER-* (performans) | Ölçülmedi. Eldeki tek veri: 233 çakışma vakası 25,88 ms, 34 bağdaştırıcı vakası 626,72 ms (sahte sunucuyla). Bunlar gereksinim doğrulaması değil, bilgi amaçlıdır |
| DB-01…DB-06 (veritabanı) | YB-17 gerçekleştirilmedi |

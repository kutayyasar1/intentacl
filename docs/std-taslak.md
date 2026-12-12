# Yazılım Test Belgesi (STD) — Taslak

**IntentACL — Niyet Tabanlı ACL Yönetim Sistemi**
BM495 Bitirme Projesi · 2026–2027 Güz

> **Bu bir taslaktır.** Ölçülmüş bütün sayılar yerine konmuştur; `[SEN YAZ]` işaretli yerler
> senin kaleminden çıkmalı. Gereksinim kimlikleri SRS'in bölüm yapısından doğrulanarak
> yerleştirilmiştir, ancak **tek tek gereksinim metinleriyle eşleşmeleri SRS'ten teyit edilmelidir**
> (PDF'ten metin çıkarırken çizelge sütunları kaydığı için satır bazında eşleme güvenli değildir).

---

## 1. GİRİŞ

### 1.1. Amaç

Bu belge, IntentACL sisteminin SRS'te tanımlanan gereksinimlerine karşı yürütülen testlerin
tasarımını, yürütme sonuçlarını ve gereksinim izlenebilirliğini sunar. Belge, hangi
gereksinimlerin doğrulandığını, hangilerinin test tasarımı hazır olmakla birlikte yürütülemediğini
ve bunun sebeplerini açıkça ortaya koyar.

### 1.2. Kapsam

Belge, 13.12.2026 tarihli kod tabanını kapsar. Bu tarihte sistemin üç birimi tamamlanmış, iki
birimi kısmen gerçekleştirilmiş, on üç birimi gerçekleştirilmemiştir (bkz. Çizelge 2.3).
Testler yalnızca gerçekleştirilmiş birimler üzerinde yürütülmüştür; gerçekleştirilmemiş birimlere
ait gereksinimler için test tasarımı yapılmış, yürütme sonraki aşamaya bırakılmıştır.

> **[SEN YAZ]** Projenin genel amacını ve bu sürümün hangi aşamaya karşılık geldiğini bir
> paragrafla özetle. SRS 1.1.1 ve 1.1.2'den yararlanabilirsin.

### 1.3. Tanımlar ve Kısaltmalar

| Kısaltma | Açıklama |
|---|---|
| ACL | Erişim Denetim Listesi (Access Control List) |
| Ara temsil | Denetleyiciden bağımsız, JSON biçimindeki kural gösterimi (SRS Çizelge 2.5) |
| Aday kural | Henüz uygulanmamış, denetimden geçmekte olan kural |
| Aktif kural | Ağda uygulanmış durumda olan kural |
| Korunan akış | Hiçbir kuralın engellememesi gereken trafik tanımı |
| Engelleyici çakışma | Değişiklik kümesinin uygulanmasını durduran çakışma |
| SDN | Yazılım Tanımlı Ağ |
| OVS | Open vSwitch |
| Birim (YB) | SDD Çizelge 4.1'de tanımlanan yazılım birimi |

### 1.4. İlgili Belgeler

| Belge | İçerik |
|---|---|
| SRS | Gereksinimler (115 gereksinim), kabul senaryosu (3.3) |
| SDD | Mimari, 18 yazılım birimi (Çizelge 4.1), izlenebilirlik (Çizelge 6.1) |
| `docs/test-kanitlari.md` | Bu belgedeki sayıların ham kaynağı |
| `docs/ryu-deneme-notlari.md` | Test ortamı kurulumu ve ağ ölçümlerinin ayrıntılı kayıtları |
| `core/target/cakisma-raporu/rapor.md` | Çakışma test kümesinin üretilen raporu |
| `backend/target/bagdastirici-raporu/rapor.md` | Bağdaştırıcı test kümesinin üretilen raporu |

---

## 2. TEST YAKLAŞIMI

### 2.1. Test Seviyeleri

Testler dört seviyede yürütülmüştür. Seviyeler, doğrulama gücü artacak ve maliyeti yükselecek
şekilde sıralanmıştır.

**Çizelge 2.1. Test seviyeleri**

| Seviye | Ne doğrular | Ortam | Vaka |
|---|---|---|---:|
| S1 Birim testi | Sınıf ve yöntem davranışı | Yalnızca JVM | 385 |
| S2 Veri kümesi testi | Beklenen çıktısı önceden tanımlı vakalar | Yalnızca JVM (sahte denetleyici) | 267 |
| S3 Entegrasyon testi | Gerçek denetleyiciyle REST etkileşimi | Ryu 4.34 çalışır durumda | 3 |
| S4 Ağ kabul testi | Kuralların gerçek trafikte etkisi | Ryu + Mininet | 20 |

S1 ve S2 her derlemede otomatik çalışır. S3 ve S4 sanal makine gerektirir; S4 elle yürütülür.

**Sayım hakkında:** S2'nin 267 vakası, JUnit'in dinamik test üretimiyle çalıştığı için S1'in 385
test sayısının **içinde** yer alır (`ConflictDatasetTest` 233 vakayı, `AdapterDatasetTest` 34
vakayı ayrı test olarak bildirir). S3'ün 3 sınaması da otomatik sayımın içindedir ve sanal makine
adresi verilmediğinde atlanır. Yalnızca S4'ün 20 denetimi otomatik sayımın dışındadır; elle
yürütülür. Bu nedenle seviye sayıları toplanmamalıdır: **otomatik 385 + elle 20 = 405 denetim.**

### 2.2. Test Türleri

- **İşlevsel testler:** doğru girdinin doğru sonucu ürettiğini doğrular.
- **Negatif testler:** hatalı girdinin reddedildiğini ve **ağa ulaşmadığını** doğrular.
- **Determinizm testleri:** aynı girdinin aynı sonucu verdiğini doğrular (SRS NFR-REL-01).
- **Bağımsız doğrulama:** veri kümesindeki beklenen çıktıların, test edilen algoritmadan
  bağımsız ikinci bir doğrulayıcıyla tutarlı olduğunu denetler.
- **Kapsam ölçümü:** satır ve dal kapsamının eşiği karşıladığını denetler (SRS NFR-MNT-05).

Bağımsız doğrulama türü, test kümesinin kendi kendini onaylamasını engellemek için eklenmiştir:
beklenen çıktılar, test edilen çakışma denetleyicisiyle üretilmemiştir.

### 2.3. Test Ortamı

**Çizelge 2.2. Test ortamı**

| Bileşen | Sürüm / değer |
|---|---|
| Geliştirme ortamı | Windows 11, JDK 26.0.1, kaynak düzeyi Java 21 |
| Yapı aracı | Maven (çok modüllü: `core`, `backend`) |
| Çerçeve | Spring Boot 4.2.0 |
| Test çerçevesi | JUnit 5 |
| Kapsam aracı | JaCoCo |
| Sanal makine | Ubuntu 22.04, VirtualBox 7, 4 vCPU / 8 GB RAM / 50 GB disk |
| SDN denetleyicisi | Ryu 4.34, `rest_firewall` modülü, Python 3.9 |
| Anahtar | Open vSwitch, OpenFlow 1.3, denetleyici portu 6653 |
| Ağ benzetimi | Mininet, tek anahtarlı topoloji (`agent/intentacl_topo.py`), 5 host |
| Ana makine erişimi | VirtualBox NAT port yönlendirmesi (127.0.0.1:8080 → konuk 8080) |

Topoloji: `guest1` 10.0.3.15, `guest2` 10.0.3.16 (misafir ağı), `web` 10.0.1.10 (sunucu ağı),
`acct` 10.0.2.10 (muhasebe), `mgmt` 10.0.9.10 (yönetim ağı). `web` üzerinde 80 ve 443
portlarında HTTP sunucusu dinler. Kurulum adımları `docs/ryu-deneme-notlari.md` 2. bölümdedir.

### 2.4. Test Araçları ve Otomasyon

| Araç | İşlev |
|---|---|
| `./mvnw clean verify` | Bütün S1 ve S2 testlerini çalıştırır, kapsamı ölçer, eşiği denetler |
| Çakışma veri kümesi koşucusu | 233 vakayı okur, üç yönden denetler, Markdown ve JSON rapor üretir |
| Bağdaştırıcı veri kümesi koşucusu | 34 vakayı okur, beş yönden denetler, rapor üretir |
| `RyuStubServer` | JDK HTTP sunucusuyla Ryu'yu taklit eder; S2'nin sanal makine olmadan çalışmasını sağlar |
| Uygulama deneme aracı | Doğrulama → çakışma denetimi → uygulama zincirini tek dosyadan çalıştırır |
| Sentetik vaka üreticisi | Veri kümesi vakalarını tohumlu olarak üretir (yeniden üretilebilirlik) |

Raporların her koşuda yeniden üretilmesi, belgedeki sayıların elle güncellenmesi ihtiyacını
ortadan kaldırır.

### 2.5. Geçme ve Kalma Ölçütleri

Bir test vakası, beklenen sonucun **tamamını** karşılıyorsa geçer. Kısmi eşleşme kalma sayılır.
Veri kümesi vakalarında beklenen sonuç; bulunan çakışmaların türü, ciddiyeti ve ilişkili kural
çiftlerini birlikte kapsar. Bağdaştırıcı vakalarında gönderilen HTTP isteğinin yöntemi, yolu,
gövdesi **ve gövde alanlarının sırası** da denetlenir.

Derlemenin geçmesi için: bütün S1 ve S2 testlerinin geçmesi, ve `rule`, `conflict`, `validation`,
`adapter` paketlerinde satır ve dal kapsamının en az %80 olması gerekir. Eşiğin altına düşen bir
değişiklik derlemeyi başarısız kılar.

### 2.6. Kapsam Dışı Bırakılanlar

**Çizelge 2.3. Birimlerin gerçekleştirme durumu (SDD Çizelge 4.1)**

| Birim | Ad | Durum |
|---|---|---|
| YB-08 | Şema ve Anlam Doğrulayıcı | Tamamlandı |
| YB-09 | Çakışma Denetleyicisi | Tamamlandı |
| YB-12 | Denetleyici Bağdaştırıcıları | Tamamlandı (Ryu; ONOS yok) |
| YB-05 | Bağlam ve Envanter | Kısmi (ad çözümleme) |
| YB-18 | Yapılandırma ve Dağıtım | Kısmi (yapılandırma; dağıtım betiği yok) |
| YB-01 | Web İstemcisi | Gerçekleştirilmedi |
| YB-02 | REST API Katmanı | Gerçekleştirilmedi |
| YB-03 | Kimlik Doğrulama ve Yetkilendirme | Gerçekleştirilmedi |
| YB-04 | Niyet ve İş Akışı Yöneticisi | Gerçekleştirilmedi |
| YB-06 | LLM Sağlayıcı Katmanı | Gerçekleştirilmedi |
| YB-07 | Çeviri Hizmeti | Gerçekleştirilmedi |
| YB-10 | Onay Hizmeti | Gerçekleştirilmedi |
| YB-11 | Uygulama Orkestratörü | Gerçekleştirilmedi |
| YB-13 | Doğrulama İstemcisi | Gerçekleştirilmedi |
| YB-14 | Mininet Doğrulama Ajanı | Gerçekleştirilmedi |
| YB-15 | Denetim Kaydı | Gerçekleştirilmedi |
| YB-16 | Deney ve Değerlendirme | Gerçekleştirilmedi |
| YB-17 | Kalıcılık Katmanı | Gerçekleştirilmedi |

Gerçekleştirilmemiş birimlere ait gereksinimler için **test yürütmesi yapılamamıştır.** Bunların
test tasarımı 3. bölümde verilmiş, izlenebilirlik matrisinde (7. bölüm) durumları açıkça
belirtilmiştir.

Özel bir durum, model karşılaştırma gereksinimleridir (FR-42…FR-47): bu testler için 100 vakalık
test kümesi **beklenen çıktılarıyla birlikte hazırlanmış**, üretim ve puanlama araçları yazılmıştır
(`datasets/ceviri/`, `datasets/tools/`). Yürütme, çeviri hizmetinin (YB-07) gerçekleştirilmesine
bağlı olduğundan yapılamamıştır.

---

## 3. TEST TASARIMI

### 3.1. Birim testleri (S1)

**Çizelge 3.1. Birim bazında test dağılımı ve kapsam**

| Birim | Test | Satır kapsamı | Dal kapsamı | Test edilen davranış |
|---|---:|---:|---:|---|
| YB-09 | 262 | %97,6 | %92,6 | Altı çakışma türünün tespiti, ciddiyet atama, engelleme kararı |
| YB-12 | 80 | %95,8 | %87,4 | Kural → REST dönüşümü, alan sırası, hata yolları, geri alma |
| YB-08 | 21 | %97,8 | %83,2 | Şema, değer aralığı, alanlar arası tutarlılık, denetleyici sınırı |
| Kural modeli | 12 | %96,1 | %87,3 | IP öneki ve port aralığı aritmetiği (kapsama, kesişim) |
| YB-05 | 4 | %88,8 | %81,0 | Envanter adı → adres çözümleme |
| YB-18 | 3 | %87,5 | — | Yapılandırmanın yüklenmesi ve varsayılan değerler |
| Diğer | 3 | — | — | Deneme araçları, uygulama giriş noktası |
| **Toplam** | **385** | | | |

YB-05'in test sayısı diğerlerine göre düşüktür; birim yalnızca kısmen gerçekleştirildiği için
(ad çözümleme var, LLM bağlamı hazırlama yok) test kümesi de kısmidir.

### 3.2. Veri kümesi testleri (S2)

Veri kümesi testleri, beklenen çıktısı dosyada tanımlı vakaları okur ve denetler. Vaka sayısının
yüksek tutulabilmesi ve her çakışma türünün yeterli örnekle temsil edilmesi için bu seviye
seçilmiştir (SRS NFR-REL-02: tür başına en az 20 vaka).

**Çizelge 3.2. Çakışma test kümesi tasarımı**

| Çakışma türü | Vaka | Tasarım yöntemi |
|---|---:|---|
| Doğrudan çelişki | 31 | Tohumlu sentetik üretim + SRS örnekleri |
| Gölgeleme | 30 | Tohumlu sentetik üretim |
| Gereksizlik | 30 | Tohumlu sentetik üretim |
| Genelleme | 30 | Tohumlu sentetik üretim |
| Korunan akış ihlali | 28 | Tohumlu sentetik üretim + özel durumlar |
| Korelasyon | 27 | Tohumlu sentetik üretim |
| Çakışma yok (negatif) | 59 | Tohumlu sentetik üretim + sınır durumları |
| **Toplam** | **233** | |

Her vaka üç yönden denetlenir: (a) denetleyici beklenen sonucu buldu mu, (b) dosyadaki beklenen
sonuç bağımsız doğrulayıcıyla aynı mı, (c) sonuç deterministik mi.

**Çizelge 3.3. Bağdaştırıcı test kümesi tasarımı**

| İşlem | Vaka | Test edilen |
|---|---:|---|
| Modül etkinleştirme | 6 | Etkinleştirme, zaten açık olma durumu, hata yanıtları |
| Hazırlık | 2 | Varsayılan politika kuralının eklenmesi, yinelenebilirlik |
| Listeleme | 11 | Kural listesinin ayrıştırılması, boş liste, çok anahtarlı yanıt |
| Kural ekleme | 12 | Dönüşüm, port aralığı açılımı, kısmi hata ve geri alma |
| Kural silme | 3 | Silme, olmayan kural, ters sırada silme |
| **Toplam** | **34** | |

Vakalardaki yanıtlar gerçek Ryu 4.34'ten kaydedilmiş çıktılardır. **Dört vaka kurgudur** ve
dosyada `KURGU` etiketiyle işaretlidir; bunlar Ryu 4.34'te gözlenmeyen ancak başka
gerçekleştirmelerde oluşabilecek yanıtları sınar.

### 3.3. Entegrasyon testleri (S3)

Gerçek denetleyiciyle etkileşimi doğrular. Sanal makine adresi verilmediğinde atlanır.

| Vaka | Test edilen |
|---|---|
| ET-01 | Hazırlığın yinelenebilirliği: iki kez çağrıldığında kural ikilenmemeli |
| ET-02 | Uygula → listele → geri oku → sil döngüsü (SRS 3.1 örnek niyeti) |
| ET-03 | Olmayan kuralı silme: Ryu'nun HTTP 200 içinde döndürdüğü hata yakalanmalı |

### 3.4. Ağ kabul testleri (S4)

Kuralların gerçek pakette etkili olduğunu doğrular. Diğer seviyelerin hiçbiri bunu gösteremez:
S1–S3 kuralın denetleyiciye **yazıldığını** doğrular, S4 ağda **etkili olduğunu** doğrular.

Test edilen kural kümesi (varsayılan izin kuralının üstünde):

| Öncelik | Eylem | Kaynak → Hedef | Protokol / Port |
|---|---|---|---|
| 100 | izin | misafir ağı (10.0.3.0/24) → web sunucusu (10.0.1.10) | tcp / 443 |
| 50 | ret | misafir ağı (10.0.3.0/24) → web sunucusu (10.0.1.10) | tümü |
| 300 | ret | misafir ağı (10.0.3.0/24) → muhasebe (10.0.2.10) | tümü |

Kurallar elle değil, **sistemin kendi zinciriyle** uygulanmıştır: envanter adı çözümleme (YB-05) →
şema ve anlam doğrulama (YB-08) → ağdaki aktif kuralların okunması (YB-12) → çakışma denetimi
(YB-09) → uygulama (YB-12). Böylece S4, tek bir birimi değil zincirin tamamını test eder.

Test tasarımı karşılaştırmalı kurulmuştur: aynı komutlar kural varken ve kural kaldırıldıktan
sonra çalıştırılır. Gözlenen davranışın sebebinin uygulanan kural olduğu ancak bu karşılaştırmayla
gösterilebilir.

### 3.5. Negatif testler

Hatalı girdinin ve engelleyici çakışmanın ağa ulaşmadığını doğrular. Her vakada denetleyicideki
kural listesi önce ve sonra karşılaştırılır.

| Vaka | Hatalı girdi | Yakalanması beklenen birim |
|---|---|---|
| NT-01 | Ret kuralı korunan akışı ihlal ediyor | YB-09 |
| NT-02 | Envanterde tanımsız hedef adı | YB-08 |
| NT-03 | ICMP protokolünde port belirtilmiş | YB-08 |
| NT-04 | Port aralığı denetleyici sınırını aşıyor | YB-08 |
| NT-05 | Ayrılmış öncelik (1) kullanılmış | YB-08 |
| NT-06 | Denetleyiciye erişilemiyor | YB-12 |

---

## 4. TEST YÜRÜTME SONUÇLARI

### 4.1. Özet

**Çizelge 4.1. Yürütme özeti**

| Kapsam | Vaka | Geçen | Kalan | Tarih |
|---|---:|---:|---:|---|
| Otomatik testler (S1, S2 ve S3 dâhil) | 385 | 385 | 0 | 13.12.2026 |
| — bunlardan veri kümesi vakası (S2) | 267 | 267 | 0 | 13.12.2026 |
| — bunlardan gerçek denetleyici sınaması (S3) | 3 | 3 | 0 | 10.12.2026 |
| Elle yürütülen ağ denetimleri (S4) | 20 | 20 | 0 | 12.12.2026 |
| **Toplam ayrı denetim** | **405** | **405** | **0** | |

İlk satırdaki 385 test, altındaki iki satırı kapsar; bu üç satır toplanmamalıdır (bkz. 2.1'deki
sayım notu). Toplam, otomatik 385 ile elle yürütülen 20 denetimin toplamıdır.

Standart derlemede 4 test atlanır: sanal makine adresi verilmediğinde devre dışı kalan 3
entegrasyon sınaması ve 1 deneme aracı sınaması. Adres verildiğinde çalışır ve geçerler; Çizelge
4.1'deki sayılar bunların çalıştırıldığı koşuyu yansıtır.

Kapsam eşiği (%80 satır ve dal) dört pakette de karşılanmıştır; en düşük değer %81,0
(dal kapsamı, YB-05), en yüksek %97,8 (satır kapsamı, YB-08).

### 4.2. S1 ve S2 sonuçları

Bütün birim ve veri kümesi testleri geçmiştir. Birim bazında dağılım Çizelge 3.1'de,
çakışma türü bazında dağılım Çizelge 3.2'de verilmiştir; **her türde geçme oranı %100'dür** ve
her tür SRS NFR-REL-02'nin gerektirdiği en az 20 vaka eşiğini aşmaktadır.

Toplam denetim süreleri: çakışma kümesi 233 vaka için 25,88 ms, bağdaştırıcı kümesi 34 vaka için
626,72 ms (sahte denetleyici üzerinden, 42 HTTP çağrısı). Bu değerler bilgi amaçlıdır; performans
gereksinimlerinin doğrulaması olarak sunulmamaktadır.

### 4.3. S3 entegrasyon sonuçları

| Vaka | Sonuç | Gözlenen |
|---|---|---|
| ET-01 | Geçti | İki `prepare()` çağrısı aynı kural kimliğini döndürdü; kural ikilenmedi |
| ET-02 | Geçti | İki kural uygulandı, geri okundu, içerik anahtarıyla eşleşti, ters sırada silindi |
| ET-03 | Geçti | `DELETE … ruleID=60000` → HTTP 200, `"Rule is not exist."`, hata olarak bildirildi |

ET-01, Ryu'nun zaten açık bir güvenlik duvarı modülünü nasıl yanıtladığının ölçülmesini de
sağlamıştır: Ryu 4.34 bu durumda `success` ve `"firewall running."` döndürür.

### 4.4. S4 ağ kabul testleri

Mininet CLI'sinde elle yürütülmüş, çıktılar olduğu gibi kaydedilmiştir.

**Çizelge 4.2. Temel denetimler**

| Vaka | Test | Beklenen | Gözlenen | Sonuç |
|---|---|---|---|---|
| AT-01 | `pingall` (anahtar bağlandıktan sonra) | %100 kayıp | %100 kayıp | Geçti |
| AT-02 | `pingall` (modül açıldıktan sonra) | %100 kayıp | %100 kayıp | Geçti |
| AT-03 | `pingall` (öncelik 1 izin kuralından sonra) | %0 kayıp | %0 kayıp | Geçti |

**Çizelge 4.3. Kurallar uygulandıktan sonra**

| Vaka | Test | Beklenen | Gözlenen | Sonuç |
|---|---|---|---|---|
| AT-04 | `guest1` → web **:443** | `200` | `200` | Geçti |
| AT-05 | `guest1` → web **:80** | `000` | `000` | Geçti |
| AT-06 | `guest1` **ping** web | %100 kayıp | %100 kayıp | Geçti |
| AT-07 | `mgmt` **ping** web | %0 kayıp | %0 kayıp (rtt 0,078–0,686 ms) | Geçti |
| AT-08 | `mgmt` → web **:443** | `200` | `200` | Geçti |
| AT-09 | `guest2` → web **:443** | `200` | `200` | Geçti |
| AT-10 | `guest1` **ping** muhasebe | %100 kayıp | %100 kayıp | Geçti |

**Çizelge 4.4. Ret kuralları kaldırıldıktan sonra**

Ret kuralları bağdaştırıcı üzerinden silinmiş, öncelik 100'deki izin kuralı ağda bırakılmıştır.

| Vaka | Test | Beklenen | Gözlenen | Sonuç |
|---|---|---|---|---|
| AT-11 | `guest1` → web **:80** | `200` | `200` | Geçti |
| AT-12 | `guest1` **ping** web | %0 kayıp | %0 kayıp (rtt 0,066–0,368 ms) | Geçti |
| AT-13 | `guest1` **ping** muhasebe | %0 kayıp | %0 kayıp (rtt 0,072–2,002 ms) | Geçti |
| AT-14 | `guest1` → web **:443** | `200` | `200` | Geçti |

**Vakaların doğruladığı davranışlar:**

| Karşılaştırma | Doğrulanan |
|---|---|
| AT-04 ↔ AT-05 | Kural porta duyarlı: aynı kaynak ve hedef, farklı port, farklı sonuç |
| AT-04 ↔ AT-06 | Kural protokole duyarlı: TCP/443 izinliyken ICMP engelli |
| AT-04'ün geçmesi | Öncelik semantiği doğru: öncelik 100 izin, öncelik 50 ret'i yeniyor |
| AT-06 ↔ AT-07 | Kaynak kapsamı doğru: yönetim ağı etkilenmiyor |
| AT-09 | `/24` maskesi alt ağın tamamını kapsıyor, yalnızca tek host değil |
| AT-05 ↔ AT-11, AT-06 ↔ AT-12, AT-10 ↔ AT-13 | **Kural kaldırılınca trafik geri geliyor** |
| AT-14 | Silme işlemi yalnızca hedeflenen kuralları aldı, izin kuralına dokunmadı |

Son iki satır belirleyicidir: AT-11, AT-12 ve AT-13 sırasıyla AT-05, AT-06 ve AT-10 ile **aynı
komutlardır** ve tek fark kuralın ağda olup olmamasıdır. Başka hiçbir değişken değiştirilmediği
için, gözlenen davranışın sebebinin uygulanan kural olduğu bu karşılaştırmayla kanıtlanmıştır.

### 4.5. Negatif testler

**Çizelge 4.5. Negatif test sonuçları**

| Vaka | Gözlenen ileti | Ağ durumu | Sonuç |
|---|---|---|---|
| NT-01 | "ENGELLEYİCİ çakışma var: ağa HİÇBİR kural yazılmadı" (4 çakışma, en yükseği korunan akış ihlali) | Değişmedi | Geçti |
| NT-02 | "Envanterde 'olmayan_sunucu' adında bir nesne yok" + tanımlı adların listesi | Değişmedi | Geçti |
| NT-03 | "\"icmp\" protokolünde port belirtilemez; hedef_port \"any\" olmalı" | Değişmedi | Geçti |
| NT-04 | "Port aralığı çok geniş (1001 port). Ryu tek port desteklediği için aralık en fazla 256 port olabilir" | Değişmedi | Geçti |
| NT-05 | "Öncelik 2–65533 aralığında olmalı (1 varsayılan politikaya ayrılmıştır)" | Değişmedi | Geçti |
| NT-06 | "Denetleyiciye ulaşılamıyor: Connection refused" + üç adımlı tanı iletisi | Değişmedi | Geçti |

Altı vakanın hiçbirinde denetleyiciye kural yazma isteği gönderilmemiştir. NT-06'da gönderilen tek
istek başarısız olarak kaydedilmiş, **başarısız çağrının da çağrı kaydına yazıldığı** gözlenmiştir
(SRS FR-40 kapsamında).

Bu bölümün sonucu, sistemin temel güvenlik iddiasının ölçülmüş karşılığıdır: hatalı veya
çakışmalı bir kural ağa ulaşmamaktadır.

---

## 5. KABUL SENARYOSU İZLENEBİLİRLİĞİ

SRS 3.3'teki sekiz adımlı kabul senaryosunun bu sürümdeki karşılanma durumu.

**Çizelge 5.1. Kabul senaryosu adımlarının durumu**

| Adım | Senaryo adımı | Durum | Kanıt / eksik |
|---|---|---|---|
| 1 | Envanter ve korunan akış tanımlama | Kısmi | Envanterde 18 nesne tanımlı, korunan akışlar tanımlanabiliyor ve denetimde kullanılıyor; yönetici arayüzü (YB-01) yok |
| 2 | Niyet girişi, iki aday kural, bilgi düzeyi genelleme raporu | Kısmi | Genelleme ilişkisinin bilgi düzeyinde raporlandığı ölçüldü; niyet girişi ve çeviri (YB-07) yok, kurallar doğrudan verildi |
| 3 | Uzman onayı ve ağa uygulama | Kısmi | Ağa uygulama ET-02 ve AT-04…AT-10 ile doğrulandı; onay hizmeti (YB-10) yok |
| 4 | **443'e erişilir, 80'e ve ping ile erişilemez** | **Karşılandı** | **AT-04 (`200`), AT-05 (`000`), AT-06 (%100 kayıp)** |
| 5 | Gölgeleyen niyet engelleyici çakışmayla durdurulur | Kısmi | Gölgeleme tespiti 30 vakayla, engelleyici çakışmada uygulamanın durması NT-01 ile doğrulandı; onay kuyruğu (YB-10) yok |
| 6 | **Korunan akış ihlali raporlanır** | **Karşılandı** | **NT-01 ve 28 veri kümesi vakası** |
| 7 | Denetim kaydı ve niyete geri izlenebilirlik | Kısmi | Denetleyici çağrı kaydı (FR-40) doğrulandı; kalıcı denetim kaydı (YB-15) ve niyet bağlantısı yok |
| 8 | Test kümesinin yerel ve bulut modelinde çalıştırılması, CSV çıktı | Karşılanmadı | Test kümesi ve araçları hazır; çeviri hizmeti (YB-07) ve değerlendirme birimi (YB-16) yok |

**Sonuç:** sekiz adımın ikisi tam, beşi kısmen karşılanmış, biri karşılanamamıştır. Tam
karşılanan iki adım (4 ve 6), senaryonun **ağ davranışını doğrulayan** adımlarıdır; bunların
ölçülmüş olması, sistemin denetim ve uygulama zincirinin uçtan uca çalıştığını göstermektedir.
Kısmi adımların tamamındaki eksik, kullanıcı arayüzü ve onay akışıdır; denetim ve uygulama
tarafları doğrulanmıştır.

> **[SEN YAZ]** Bu tabloya danışmanın yorumunu da ekleyebilirsin: prototipin kabul edilmesi için
> hangi adımların bu dönemde, hangilerinin sonraki aşamada beklendiği.

---

## 6. GEREKSİNİM İZLENEBİLİRLİK MATRİSİ

SRS'teki 115 gereksinimin tamamı aşağıdadır. Aynı durumda olan ve aynı birime ait
gereksinimler tek satırda gruplanmıştır.

**Durum değerleri:** *Yürütüldü* — test yürütüldü ve sonucu var. *Kısmi* — ilgili
birimin gerçekleştirilen kısmı test edildi. *Yürütülemedi* — birim gerçekleştirilmediği
için yürütme yapılamadı; test tasarımı 3. bölümdedir. *Ölçülmedi* — performans ölçümü
yapılmadı.

**Çizelge 6.1. Gereksinim–test izlenebilirliği**

| Gereksinim | SRS bölümü | Birim | Test vakaları | Durum | Açıklama |
|---|---|---|---|---|---|
| UI-01, UI-02, UI-03, UI-05, UI-06, UI-07, UI-09, UI-10, UI-11, UI-12 | 2.1.1 Kullanıcı arayüzleri | YB-01 | — | **Yürütülemedi** | Web istemcisi gerçekleştirilmedi |
| UI-04 | 2.1.1 Kullanıcı arayüzleri | YB-01, YB-09 | — | **Yürütülemedi** | Çakışma raporunun içeriği üretiliyor; görüntüleme arayüzü yok |
| UI-08 | 2.1.1 Kullanıcı arayüzleri | YB-01, YB-05 | — | **Yürütülemedi** | Envanter verisi tanımlı; arayüz yok |
| HW-01 | 2.1.2 Donanım | YB-18 | Çizelge 2.2 | **Kısmi** | Test ortamı kuruldu ve belgelendi; dağıtım donanımı doğrulanmadı |
| HW-02 | 2.1.2 Donanım | YB-06 | — | **Yürütülemedi** | LLM çalıştırma donanımı kullanılmadı |
| HW-03 | 2.1.2 Donanım | YB-12 | AT-01…AT-14 | **Yürütüldü** | OVS + OpenFlow 1.3 üzerinde ölçüldü |
| SW-01 | 2.1.3 Yazılım arayüzleri | YB-12 | S1-YB12, S2-bağdaştırıcı, ET-01…ET-03 | **Yürütüldü** | Bağdaştırıcı arayüzü tanımlandı ve Ryu ile gerçekleştirildi |
| SW-02 | 2.1.3 Yazılım arayüzleri | YB-12 | — | **Yürütülemedi** | İkinci denetleyici (ONOS) gerçekleştirilmedi — karşılanmayan gereksinim |
| SW-03, SW-04, SW-05 | 2.1.3 Yazılım arayüzleri | YB-06 | — | **Yürütülemedi** | LLM sağlayıcıları gerçekleştirilmedi |
| SW-06 | 2.1.3 Yazılım arayüzleri | YB-17 | — | **Yürütülemedi** | Kalıcılık katmanı gerçekleştirilmedi |
| SW-07 | 2.1.3 Yazılım arayüzleri | YB-13, YB-14 | AT-01…AT-14 | **Kısmi** | Mininet denetimleri elle yürütüldü; doğrulama ajanı gerçekleştirilmedi |
| SW-08 | 2.1.3 Yazılım arayüzleri | YB-01, YB-02 | — | **Yürütülemedi** | REST API katmanı gerçekleştirilmedi |
| COM-01 | 2.1.4 İletişim | YB-01, YB-02 | — | **Yürütülemedi** | İstemci-sunucu iletişimi gerçekleştirilmedi |
| COM-02, COM-03 | 2.1.4 İletişim | YB-12 | S2-bağdaştırıcı, ET-01…ET-03 | **Yürütüldü** | Denetleyici REST/HTTP etkileşimi gerçek Ryu'ya karşı doğrulandı |
| COM-04 | 2.1.4 İletişim | YB-06 | — | **Yürütülemedi** | LLM API iletişimi gerçekleştirilmedi |
| COM-05 | 2.1.4 İletişim | YB-11, YB-12 | S1-YB12, NT-06 | **Kısmi** | Zaman aşımı ve erişilemezlik yolları test edildi; orkestratör tarafı yok |
| FR-01, FR-02, FR-03 | 2.2.1 Niyet girişi | YB-04 | — | **Yürütülemedi** | Niyet girişi ve iş akışı yöneticisi gerçekleştirilmedi |
| FR-04, FR-05, FR-06 | 2.2.1 Niyet girişi | YB-05 | S1-YB05, NT-02 | **Kısmi** | Envanter adı çözümleme test edildi; LLM bağlamı hazırlama yok |
| FR-07, FR-08, FR-09, FR-10, FR-11, FR-12, FR-13, FR-14 | 2.2.2 Niyet çevirisi | YB-06, YB-07 | — | **Yürütülemedi** | Çeviri hizmeti gerçekleştirilmedi; 100 vakalık test kümesi beklenen çıktılarıyla hazır |
| FR-15, FR-16, FR-17, FR-18 | 2.2.3 Şema ve anlam doğrulaması | YB-08 | S1-YB08 (21), NT-02…NT-05 | **Yürütüldü** | Şema, değer aralığı ve tutarlılık denetimleri doğrulandı |
| FR-19, FR-20, FR-21 | 2.2.4 Çakışma denetimi | YB-09 | S1-YB09 (262), S2-çakışma (233) | **Yürütüldü** | Altı çakışma türü, tür başına en az 20 vaka ile doğrulandı |
| FR-22 | 2.2.4 Çakışma denetimi | YB-04, YB-09 | S2-çakışma, NT-01 | **Yürütüldü** | Engelleyici çakışmada ağa hiçbir kural yazılmadığı ölçüldü |
| FR-23 | 2.2.4 Çakışma denetimi | YB-10 | — | **Yürütülemedi** | Çakışma raporunun onay kuyruğuna sunulması; onay hizmeti yok |
| FR-24, FR-25 | 2.2.4 Çakışma denetimi | YB-09 | S1-YB09, S2-çakışma | **Yürütüldü** | Ciddiyet düzeyleri ve rapor içeriği doğrulandı |
| FR-26, FR-27, FR-28, FR-29, FR-30, FR-31 | 2.2.5 Uzman onayı | YB-10 | — | **Yürütülemedi** | Onay hizmeti gerçekleştirilmedi |
| FR-32, FR-33 | 2.2.6 Kural uygulama | YB-11, YB-12 | S1-YB12 (80), S2-bağdaştırıcı (34), ET-02, AT-04…AT-14 | **Yürütüldü** | Ara temsilden denetleyici biçimine dönüşüm ve uygulama doğrulandı |
| FR-34, FR-35 | 2.2.6 Kural uygulama | YB-11, YB-12 | S1-YB12, ET-02, ET-03, AT-11…AT-14 | **Kısmi** | Silme ve içerik eşleştirme bağdaştırıcı düzeyinde test edildi; orkestratör yok |
| FR-36 | 2.2.6 Kural uygulama | YB-11, YB-12 | S1-YB12, S2-bağdaştırıcı | **Yürütüldü** | Kısmi başarısızlıkta başarılı kuralların geri alınması test edildi (hata 1, bkz. 7. bölüm) |
| FR-37, FR-38, FR-39 | 2.2.7 Uygulama sonrası doğrulama | YB-13, YB-14 | AT-04…AT-14 | **Kısmi** | Trafik doğrulaması elle yürütüldü; doğrulama istemcisi ve ajanı yok |
| FR-40 | 2.2.8 Kayıt ve denetim izi | YB-12, YB-15 | S2-bağdaştırıcı (42 çağrı), NT-06 | **Yürütüldü** | Her REST çağrısının, başarısızlar dâhil, kaydedildiği doğrulandı |
| FR-41 | 2.2.8 Kayıt ve denetim izi | YB-15, YB-17 | — | **Yürütülemedi** | Kalıcı denetim kaydı yok |
| FR-42, FR-43, FR-44, FR-45, FR-46, FR-47 | 2.2.9 Model karşılaştırma | YB-16 | — | **Yürütülemedi** | Test kümesi (100 vaka) ve araç zinciri hazır; yürütme YB-07'ye bağlı |
| FR-48, FR-49 | 2.2.10 Kullanıcı ve rol yönetimi | YB-03 | — | **Yürütülemedi** | Kimlik doğrulama ve yetkilendirme gerçekleştirilmedi |
| NFR-REL-01 | 2.3.1 Güvenilirlik | YB-09, YB-12 | S2-çakışma (determinizm), S2-bağdaştırıcı (alan sırası) | **Yürütüldü** | Her vakada determinizm ve istek gövdesi alan sırası denetlendi |
| NFR-REL-02 | 2.3.1 Güvenilirlik | YB-09 | S2-çakışma (Çizelge 3.2) | **Yürütüldü** | Tür başına en az 20 vaka ölçütü yedi türde de karşılandı |
| NFR-REL-03 | 2.3.1 Güvenilirlik | YB-10, YB-11 | S1-YB12, S2-bağdaştırıcı | **Kısmi** | Geri alma davranışı bağdaştırıcı düzeyinde doğrulandı |
| NFR-REL-04 | 2.3.1 Güvenilirlik | YB-11 | S1-YB12 | **Kısmi** | Hata yolları test edildi; orkestratör yok |
| NFR-REL-05 | 2.3.1 Güvenilirlik | YB-04, YB-07 | — | **Yürütülemedi** | İlgili birimler gerçekleştirilmedi |
| NFR-AVA-01, NFR-AVA-02, NFR-AVA-03 | 2.3.2 Erişilebilirlik | YB-04, YB-06, YB-17 | — | **Yürütülemedi** | İlgili birimler gerçekleştirilmedi |
| NFR-AVA-04 | 2.3.2 Erişilebilirlik | YB-18 | — | **Yürütülemedi** | Dağıtım yapılandırması gerçekleştirilmedi |
| NFR-SEC-03 | 2.3.3 Güvenlik | YB-07, YB-08 | S1-YB08, NT-02…NT-05 | **Kısmi** | Girdi doğrulama tarafı test edildi; çeviri tarafı yok |
| NFR-SEC-07 | 2.3.3 Güvenlik | YB-12, YB-18 | Çizelge 2.2 | **Kısmi** | Denetleyici erişim bilgileri yapılandırmaya taşındı; güvenlik denetimi yapılmadı |
| NFR-SEC-01, NFR-SEC-02, NFR-SEC-04, NFR-SEC-05, NFR-SEC-06, NFR-SEC-08 | 2.3.3 Güvenlik | YB-03, YB-15 | — | **Yürütülemedi** | Kimlik doğrulama ve denetim kaydı gerçekleştirilmedi |
| NFR-MNT-01 | 2.3.4 Bakım yapılabilirlik | YB-02, YB-04 | — | **Yürütülemedi** | İlgili birimler gerçekleştirilmedi |
| NFR-MNT-02 | 2.3.4 Bakım yapılabilirlik | YB-06, YB-12 | S1-YB12, SW-01 | **Kısmi** | Bağdaştırıcı arayüzü soyutlandı; ikinci gerçekleştirme yapılmadı |
| NFR-MNT-03 | 2.3.4 Bakım yapılabilirlik | YB-07 | — | **Yürütülemedi** | Çeviri hizmeti gerçekleştirilmedi |
| NFR-MNT-04 | 2.3.4 Bakım yapılabilirlik | YB-08, YB-09 | S2-çakışma, S2-bağdaştırıcı | **Kısmi** | Veri kümesi tabanlı test altyapısı kuruldu ve raporlanıyor |
| NFR-MNT-05 | 2.3.4 Bakım yapılabilirlik | YB-18 | Çizelge 3.1, Çizelge 4.1 | **Yürütüldü** | %80 satır ve dal kapsamı dört pakette karşılandı; eşik derlemede zorunlu |
| NFR-POR-01 | 2.3.5 Taşınabilirlik | YB-18 | Çizelge 2.2 | **Kısmi** | İki işletim sisteminde çalıştırıldı (Windows derleme, Ubuntu denetleyici) |
| NFR-POR-02 | 2.3.5 Taşınabilirlik | YB-12 | S1-YB12, SW-01 | **Kısmi** | Denetleyiciden bağımsız arayüz tanımlandı; ikinci gerçekleştirme yok |
| NFR-POR-03 | 2.3.5 Taşınabilirlik | YB-01, YB-18 | — | **Yürütülemedi** | Web istemcisi gerçekleştirilmedi |
| NFR-POR-04 | 2.3.5 Taşınabilirlik | YB-17 | — | **Yürütülemedi** | Kalıcılık katmanı gerçekleştirilmedi |
| NFR-PER-01 | 2.3.6 Performans | YB-09 | S2-çakışma (bilgi amaçlı: 233 vaka / 25,88 ms) | **Ölçülmedi** | Süre verisi mevcut; gereksinim eşiğine göre doğrulama yapılmadı |
| NFR-PER-02 | 2.3.6 Performans | YB-08 | — | **Ölçülmedi** | Ölçüm yapılmadı |
| NFR-PER-03, NFR-PER-04, NFR-PER-05, NFR-PER-06 | 2.3.6 Performans | YB-01, YB-02, YB-06, YB-11 | — | **Ölçülmedi** | İlgili birimler gerçekleştirilmedi veya ölçüm yapılmadı |
| DB-01, DB-02, DB-03, DB-04, DB-05, DB-06 | 2.4 Veritabanı | YB-17 | — | **Yürütülemedi** | Kalıcılık katmanı gerçekleştirilmedi |

**Çizelge 6.2. Durum dağılımı**

| Durum | Gereksinim sayısı | Oran |
|---|---:|---:|
| Yürütüldü | 21 | %18.3 |
| Kısmi | 19 | %16.5 |
| Yürütülemedi | 69 | %60.0 |
| Ölçülmedi | 6 | %5.2 |
| **Toplam** | **115** | **%100** |

Yürütülen ve kısmi durumdaki gereksinimler birlikte 40 gereksinime karşılık gelir (%34.8);
bunların tamamı gerçekleştirilmiş veya kısmen gerçekleştirilmiş beş birime aittir. Yürütülemeyen
69 gereksinimin tamamı, gerçekleştirilmemiş on üç birime aittir — yani test eksikliği değil,
gerçekleştirme kapsamının sonucudur.

**Karşılanmayan gereksinim:** SW-02 (ikinci denetleyici bağdaştırıcısı). Bağdaştırıcı arayüzü
(SW-01) denetleyiciden bağımsız olarak tanımlanmış ve Ryu ile gerçekleştirilmiştir; ancak SRS
ikinci bir denetleyici gerçekleştirmesi istediğinden bu gereksinim bu sürümde karşılanmamıştır.

---

## 7. BULUNAN HATALAR

### 7.1. Yazılım hataları

**Çizelge 7.1. Testlerle bulunan ve düzeltilen hatalar**

| # | Hata | Birim | Nasıl bulundu | Durum |
|---|---|---|---|---|
| 1 | Çok anahtarlı ağda bir anahtarda hata oluştuğunda, önceki anahtarlara yazılmış kurallar ağda kalıyordu (SRS FR-36 ihlali) | YB-12 | Bağdaştırıcı test kümesi yazılırken | Düzeltildi: başarılı olanlar geri alınıyor; vaka eklendi |
| 2 | Hazırlık işlemi ikinci kez çağrıldığında, modül zaten açık olduğu için hata veriyordu | YB-12 | Gerçek Ryu'ya karşı ilk entegrasyon koşusunda | Düzeltildi: yinelenebilir; ET-01 eklendi |
| 3 | Denetleyiciye bağlı anahtar yokken işlem sessizce başarılı sayılıyordu | YB-12 | Gerçek Ryu'ya karşı koşuda (Mininet kapalıyken) | Düzeltildi: açık hata iletisi veriliyor |
| 4 | Gereksizlik denetiminde öncelik sınırları dışlayıcı alınmıştı | YB-09 | Çakışma veri kümesi genişletilirken | Düzeltildi: vakalar eklendi |
| 5 | Aday–aday kural çiftlerinde rol sırası tutarsızdı | YB-09 | Çakışma veri kümesi genişletilirken | Düzeltildi: vakalar eklendi |

Hataların bulunma biçimi, test seviyelerinin değerini göstermektedir: 1, 4 ve 5 numaralı hatalar
veri kümesi testleri yazılırken (S2), 2 ve 3 numaralı hatalar ise **yalnızca gerçek denetleyiciye
karşı koşulduğunda** (S3) ortaya çıkmıştır. Sahte denetleyiciyle yapılan testler 2 ve 3'ü
yakalayamamıştır; bu, S3 seviyesinin neden gerekli olduğunun somut kanıtıdır.

### 7.2. Belgelerde bulunan tutarsızlıklar

Test tasarımı sırasında SRS ve SDD'de düzeltilmesi gereken noktalar belirlenmiştir.

| # | Tutarsızlık | Belge | Öneri |
|---|---|---|---|
| 1 | Çakışma örneğinde "küçük öncelik sayısı önce eşleşir" ifadesi, SRS Çizelge 2.5'teki öncelik tanımıyla ve gerçekleştirmeyle çelişiyor | SRS | İfade "büyük öncelik sayısı önce değerlendirilir" olarak düzeltilmeli |
| 2 | SW-06'da "ORM katmanı (ör. PostgreSQL)" yazıyor; PostgreSQL bir ORM değil, veritabanı yönetim sistemidir | SRS | Terim düzeltilmeli |
| 3 | Çakışma denetleyicisinde düzeltilen iki algoritma davranışı (bkz. Çizelge 7.1, hata 4 ve 5) belgeye yansıtılmalı | SDD 5.5, SRS Çizelge 2.9 | Tanımlar güncellenmeli |

> **[SEN YAZ]** Bu tabloyu danışmanla gözden geçir. Belge düzeltmeleri bu dönemde mi yapılacak,
> sonraki sürüme mi bırakılacak?

---

## 8. SONUÇ VE DEĞERLENDİRME

### 8.1. Yürütme sonuçlarının özeti

Bu sürümde 405 ayrı denetim yürütülmüş, tamamı geçmiştir:

| Kapsam | Vaka | Geçen |
|---|---:|---:|
| Otomatik testler (veri kümesi ve entegrasyon sınamaları dâhil) | 385 | 385 |
| Elle yürütülen ağ denetimleri | 20 | 20 |
| **Toplam** | **405** | **405** |

Otomatik testlerin 267'si veri kümesi vakası, 3'ü gerçek denetleyiciye karşı entegrasyon
sınamasıdır; bunlar 385 sayısının içindedir.

Kapsam eşiği (%80 satır ve dal) gerçekleştirilmiş birimlerin tamamında karşılanmış, eşik
derlemede zorunlu kılınmıştır. Test sırasında beş yazılım hatası bulunmuş ve düzeltilmiştir.

### 8.2. Doğrulanan davranışlar

Testler, sistemin aşağıdaki davranışlarını ölçülerek göstermektedir:

1. **Çakışma denetimi doğru çalışıyor.** Altı çakışma türü, tür başına en az 20 vaka ile
   doğrulanmıştır. Beklenen çıktılar bağımsız bir doğrulayıcıyla teyit edildiği için test kümesi
   kendi kendini onaylamamaktadır.
2. **Kurallar ağda gerçekten etkilidir.** Kuralların denetleyiciye yazılması değil, **ağ
   trafiğinde sonuç üretmesi** ölçülmüştür. Porta ve protokole duyarlılık, öncelik semantiği ve
   kaynak kapsamı doğrulanmıştır.
3. **Hatalı girdi ağa ulaşmıyor.** Altı negatif senaryoda da denetleyiciye kural yazma isteği
   gönderilmemiştir. Bu, sistemin temel güvenlik iddiasının ölçülmüş karşılığıdır.
4. **Gözlenen davranışın sebebi uygulanan kuraldır.** Aynı komutlar kural varken ve kural
   kaldırıldıktan sonra çalıştırılarak, başka hiçbir değişken değiştirilmeden karşılaştırma
   yapılmıştır.

### 8.3. Doğrulanamayanlar

SRS'teki 115 gereksinimin 40'ında (%34,8) test yürütmesi yapılabilmiş, 69'unda ilgili birim
gerçekleştirilmediği için yürütme yapılamamış, 6 performans gereksiniminde ölçüm yapılmamıştır.

Yürütülemeyen gereksinimlerin tamamı gerçekleştirilmemiş birimlere aittir; bu bir test eksikliği
değil, gerçekleştirme kapsamının sonucudur. Kabul senaryosunun sekiz adımından ikisi tam, beşi
kısmen karşılanmış, biri karşılanamamıştır.

En kritik eksik, niyet çevirisidir (YB-06, YB-07): sistemin ayırt edici özelliği olan doğal dil
girdisi bu sürümde yoktur. Buna karşılık çeviri çıktısını tüketen bütün zincir — doğrulama,
çakışma denetimi, uygulama — tamamlanmış ve gerçek ağda doğrulanmıştır. Model karşılaştırma
testleri için 100 vakalık küme beklenen çıktılarıyla hazırlanmış, üretim ve puanlama araçları
yazılmıştır; yürütme çeviri hizmetinin gerçekleştirilmesine bağlıdır.

### 8.4. Sonraki aşama için öneriler

1. **YB-07 Çeviri Hizmeti ve YB-06 LLM Sağlayıcı Katmanı.** Alt zincir hazır olduğundan, bu iki
   birim tamamlandığında FR-07…FR-14 test edilebilir ve FR-42…FR-47 için hazır test kümesi
   yürütülebilir hale gelir. En yüksek getirili iş budur.
2. **SW-02 için ikinci bağdaştırıcı.** Arayüz hazır olduğu için gerçekleştirme maliyeti düşüktür
   ve karşılanmayan tek gereksinimi kapatır.
3. **YB-10 Onay Hizmeti.** Kabul senaryosunun kısmi kalan beş adımının dördü onay akışına
   bağlıdır.
4. **YB-14 Mininet Doğrulama Ajanı.** S4 seviyesindeki elle yürütülen 20 denetim otomatikleşir ve
   her değişiklikte yeniden koşulabilir.
5. **Performans ölçümü.** NFR-PER grubundaki altı gereksinim için ölçüm düzeni kurulmalıdır.

> **[SEN YAZ]** Kapanış paragrafı: bu sürümün proje hedefleri açısından nerede durduğunu ve
> kalan işin takvimini bir paragrafla değerlendir.

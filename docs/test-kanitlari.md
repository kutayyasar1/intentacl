# Test kanıtları (STD için ham veri)

Bu dosya **STD'nin kendisi değildir.** STD yazılırken kullanılacak, ölçülmüş sayıları ve kanıt
dosyalarının yerlerini bir arada tutar. Bütün sayılar `clean verify` çıktısından ve sanal makinede
yapılan ölçümlerden gelir; hiçbiri tahmin değildir. Ölçüm tarihleri: ağ denetimleri ve YB-08/09/12
sayıları 12.12.2026, LLM katmanı (YB-06), çeviri hizmeti (YB-07) ve çeviri test kümesi 14.12.2026,
iş akışı (YB-04), REST API (YB-02) ve kalıcılık (YB-17) 17.12.2026; denetim kaydı (YB-15), etki özeti,
envanter düzenleme (YB-05, UI-08) 20.12.2026; ağ doğrulaması ve geri alma (YB-13, YB-14) ve bütün birim
tablosu 21.12.2026.

Yeniden üretme: `.\mvnw.cmd clean verify` (bütün testler ve kapsam) — sanal makine gerektirmez.
Sanal makine gerektiren ölçümler 7. maddede ayrıca belirtilmiştir.

## 1. Genel özet

| Ölçüt | Değer |
|---|---|
| Toplam otomatik test | **810** (Maven: 304 çekirdek + 506 arka uç) ve doğrulama ajanının 10 Python birim testi |
| Kalan (başarısız) | **0** |
| Atlanan | 7 (sanal makine ya da gerçek LLM gerektirdiği için atlanan sınamalar) |
| Dosya tabanlı test vakası | **267** (233 çakışma + 34 bağdaştırıcı) |
| Çeviri test kümesi | **100 vaka / 200 niyet cümlesi** (yürütme gerçek LLM gerektirir) |
| Ölçülen çeviri doğruluğu | **Dördüncü sınama kümesi (yansız, istem v10, 120 cümle): %72,5 `qwen2.5:7b-instruct`, %69,2 `llama3.1:8b`** (%95 aralık %64–80 ve %60–77). Silme kümesi (60 cümle, v10): %71,7 ve %86,7. İkinci sınama kümesi (istem v9): %68,3 ve %76,7. Birinci sınama kümesi (istem v8): %80,0 ve %84,2. Geliştirme kümesi (200 cümle, istem buna bakılarak yazıldı): %89,0 ve %86,5, istem v8 (v6: %84,0 ve %85,0; v4: %74,0 ve %70,0) |
| Elle yürütülen ağ denetimi | **20** (14 işlevsel + 6 negatif) |
| Başarım (NFR-PER-01…06) | **6/6 eşiğin altında** (11. bölüm): çakışma denetimi en kötü 22 ms (eşik 1 sn), 10 kuralın Ryu'ya uygulanması en kötü 155 ms (eşik 5 sn), çeviri ilk deneme ortalaması 3,5–5,0 sn (eşik 30 sn) |
| Kapsam eşiği | %80 satır ve dal, `verify` aşamasında **zorunlu** (SRS NFR-MNT-05) |

**Sayım notu:** Dosya tabanlı 267 vaka ve 4 entegrasyon sınaması, JUnit dinamik testleri olarak
810 sayısının **içinde** yer alır; bu satırlar toplanmamalıdır. Çeviri test kümesinin 200 cümlesi
810'un **dışındadır**: yürütmesi gerçek bir LLM gerektirdiği için varsayılan derlemede atlanır
(bkz. 5. madde). Otomatik sayımın dışında kalan diğer şey elle yürütülen 20 ağ denetimidir —
LLM gerektirmeyen ayrı denetim toplamı **830**'dur (ajanın 10 Python testi `python -m unittest
test_dogrulama_ajani` ile `agent/` içinde ayrıca koşar ve bu toplama katılmamıştır).

## 2. Birim bazında test sayısı ve kapsam

| Birim | Test | Satır kapsamı | Dal kapsamı |
|---|---:|---:|---:|
| YB-09 Çakışma Denetleyicisi | 281 | %98,1 | %94,3 |
| YB-12 Denetleyici Bağdaştırıcıları (çağrı kaydı dahil, FR-40/41) | 84 (80 + 3 çağrı kaydı + 1 bozuk yanıtın kaydı; 3 atlanan) | %95,8 | %89,2 |
| YB-07 Çeviri Hizmeti (kendi içinde çelişen ve etkisiz çevirinin geri gönderilmesi dahil) | 41 (33 + 8 öz tutarlılık) | %100 | %95,3 |
| YB-06 LLM Sağlayıcı Katmanı (model ayarları dahil, UI-10) | 38 (29 + 3 model listesi + 6 ayar hizmeti) | %97,7 | %92,3 |
| YB-16 Deney ve Değerlendirme (test kümesi okuyucu, puanlayıcı, rapor, arayüzden deney) | 40 (26 küme ve puanlayıcı + 4 bozuk küme + 9 deney hizmeti + 1 atlanan gerçek LLM deneyi) | %97,1 | %91,0 |
| YB-08 Şema ve Anlam Doğrulayıcı (küme içi gereksiz kural denetimi ve v10 silme eşleştirmesi dahil) | 52 (45 + 7 tarifle silme) | %98,6 | %89,4 |
| Kural modeli (YB-09/YB-12 altyapısı) | 12 | %96,1 | %88,2 |
| YB-04 Niyet ve İş Akışı Yöneticisi (düzeltme iste, görevler ayrılığı, kuralların kaynağı, etki özeti, envanter değişikliğinin ağ denetimi, çağrıların kümeye bağlanması ve ağ ekranından kaldırma dahil) | 57 (44 + 6 etki özeti + 3 envanter denetimi + 1 çağrı bağlama + 3 kaldırma; geri alma YB-13 satırında) | %99,4 | %94,2 |
| YB-17 Kalıcılık | 68 (13 küme deposu + 3 kullanıcı deposu + 4 denetim kaydı deposu + 2 envanter sürümü deposu + 1 model ayarı deposu + 1 denetleyici çağrı deposu + 1 doğrulama sonucu deposu + 1 çökme + 42 iş akışı senaryosu veritabanıyla) | %98,4 | %89,7 |
| YB-02 REST API | 29 (8 küme/ağ + 2 yedek + 6 denetim kaydı + 3 envanter + 4 ayarlar + 2 deney + 1 denetleyici çağrıları + 2 doğrulama ve geri alma + 1 kaldırma) | %98,3 | %86,9 |
| YB-03 Kimlik Doğrulama ve Yetkilendirme | 17 (6 kullanıcı hizmeti + 11 uçtan uca güvenlik) | %100 | %95,5 |
| YB-15 Denetim Kaydı | 7 (deposu YB-17'de, ucu YB-02'de, uçtan uca kaydı YB-03'te sayıldı) | %100 | %100 |
| YB-18 Yapılandırma (güvenlik yapılandırması dahil) | 23 (20 + 3 doğrulama ayarı) | %97,1 | %83,8 |
| YB-05 Bağlam ve Envanter (envanter düzenleme dahil) | 18 (7 + 11 envanter hizmeti) | %98,5 | %92,7 |
| YB-13 Doğrulama İstemcisi ve geri alma (FR-37…39) | 36 (18 doğrulama ve geri alma senaryosu + 7 HTTP istemcisi + 11 erişim modeli, çekirdekte) | arka uç %96,6; çekirdek %100 | arka uç %90,7; çekirdek %98,4 |
| YB-14 Mininet Doğrulama Ajanı (Python) | 10 (Maven toplamının dışında) | — | — |
| Deneme araçları (test aracı) | 3 (2 atlanan) | — | — |
| Uygulama giriş noktası ve arayüzün sunulması (YB-01) | 2 | %33,3 | — |

Kapsam kapısı `rule`, `conflict`, `validation`, `adapter`, `llm`, `translation`, `context`, `workflow`,
`api`, `persistence`, `auth`, `audit`, `experiment` ve `verification` (çekirdek) paketlerinde uygulanır; eşiğin altına düşerse derleme başarısız olur. Kanıt: `core/target/site/jacoco/index.html`,
`backend/target/site/jacoco/index.html`.

**UI-10 (model ayarları) üzerine not.** 20.12.2026'da eklendi. Sınananlar: dosyadaki ayarla başlama,
her kaydın yeni sürüm olması ve çeviri hizmetine hemen uygulanması (sonraki çeviri yeni modeli kullanır),
yeniden açılışta son sürümün uygulanması, geçersiz model adı, sıcaklık (aralık dışı ve NaN), yeniden
deneme ve zaman aşımının reddi, değişiklik yokken ret, eski sürüme dayanan kaydın 409 ile reddi, aynı
veritabanını kullanan başka bir uygulamanın kaydettiği sürümün önce uygulanması, başka bir sağlayıcı
için yapılmış kaydın uygulanmaması, kurulamayan sağlayıcıda (ör. API anahtarı yok) hiçbir şeyin
kaydedilmemesi, denetim kaydına “önce → sonra” özetinin kilit içinde hesaplanıp yazılması, adreslerde
kullanıcı adı/parola ve sorgu dizgesinin gizlenmesi, model listesinin Ollama (`/api/tags`) ve OpenAI
uyumlu (`/v1/models`, anahtarla) biçimlerinden okunması ve hata durumları (502). Ayarları herkes görür,
yalnızca Yönetici değiştirir (`SecurityIntegrationTest`).

**YB-16 üzerine not.** Test kümesi okuyucusu, puanlayıcı ve rapor 20.12.2026'da test kodundan uygulamaya
taşındı; aynı kod hem `TranslationExperimentTest` hem Deneyler ekranı tarafından kullanılır. Sınananlar
(gerçek test kümesi, sahte model): bütün cümlelerin puanlanıp rapor klasörüne Markdown, JSON ve CSV
yazılması, aynı anda tek deney, durdurmanın o anki cümleden sonra etkili olması ve ikinci durdurma
isteğinin yeni bir istek sayılmaması, sağlayıcı hatalarının sayılıp deneyi düşürmemesi, beklenmeyen bir
hatanın deneyi “Hata” durumunda bitirmesi, rapor yazılamazsa bunun bildirilmesi ve sonuçların bellekte
kalması, uygulama kapanırken çalışan deneyin durdurulup raporunun yazılması (süre dolarsa iş
parçacığının kesilmesi), eski deneylerin listeden düşmesi (son 20), küçük örneklemde bütün kalıpların
temsil edilmesi, CSV hücrelerinde formül önleme ve tırnaklama, test kümesi okunamazsa dosya yolu
göstermeyen 503 iletisi, bozuk küme dosyalarının (24 ayrı biçim hatası) anlaşılır iletiyle reddi.
Deney uçlarına yalnızca Yönetici erişir.

**FR-41 (denetleyici çağrı kaydı) üzerine not.** 20.12.2026'da eklendi. Sınananlar: yazma
çağrılarının ve başarısız her çağrının saklanıp başarılı okumaların saklanmaması, onaydaki çağrıların
(geri alma dahil) kümenin numarasıyla, küme dışındakilerin numarasız saklanması, iç içe kapsamın
önceki kümeye dönmesi, kayıt yazılamazsa diğer kayıtların ve ağdaki işlemin sürmesi, uzun gövdelerin
kısaltılması, satırların değiştirilememesi ve silinememesi, var olmayan kümeye bağlanamaması (yabancı
anahtar), sayfalama (son sayfada “sonraki sayfa” bildirilmez) ve HTTP 200 dönen ama içi bozuk bir
yanıtın (kural listesinde `switch_id` yok, eklenen kuralda `rule_id` yok) kayda başarısız ve tek kez
yazılması. Çağrıları yalnızca Ağ Uzmanı ve Yönetici görür (`SecurityIntegrationTest`).

**YB-05 üzerine not.** 20.12.2026'da envanter düzenleme eklendi ve test sayısı 7'den 18'e çıktı.
Sınananlar: dosyadan başlama ve her kaydın yeni sürüm olması, yeniden açılışta son sürümün okunması,
korunan akışların yeni adreslere uyması, korunan akışın kullandığı adın silinememesi ve hizmete
çevrilememesi, eski sürüme dayanan değişikliğin reddi (aynı uygulamada ve aynı veritabanını kullanan iki
uygulama arasında), değişiklik yokken ve yinelenen adda ret, kayıtlı sürüm korunan akışlarla uyuşmazsa
açılışın sürüm numarasını söyleyerek durması. `InventoryGuardTest` ağda zaten duran bir ret kuralının
yeni adreslerle korunan bir akışı kesmesini ve ağ okunamazken değişiklik yapılmamasını sınar.

**YB-15 üzerine not.** `SecurityIntegrationTest` uygulamanın tamamında 16 olayı sırasıyla denetler (ilk
yönetici, kullanıcı oluşturma, oturum açma ve başarısız deneme, rol değişikliği, devre dışı bırakma,
parola işlemleri, yedek, niyet, onay, yetkisiz istekler, çıkış), kayıtta hiçbir parolanın geçmediğini
ve kaydı yalnızca Yöneticinin görebildiğini doğrular. Ayrıca `curl -u` ile yanlış parolanın ve devre
dışı bırakılan kullanıcının oturumunun sunucu tarafından kapatılmasının kayda geçtiği sınanır. Tablo
yalnızca eklenebilir: güncelleme, silme ve `INSERT OR REPLACE` reddedilir.

**YB-17 üzerine not.** İş akışının senaryoları (`IntentWorkflowServiceTest`) bir kez bellekteki
depoyla, bir kez de SQLite veritabanıyla (`WorkflowOnDatabaseTest`) koşar. Senaryolar depodan okunan
kümeyi servisin döndürdüğüyle karşılaştırdığı için bu, kümenin JSON'a yazılıp okunduğunda hiçbir
alanını kaybetmediğini de sınar. Depo sınamaları ayrıca şunları denetler: dosyadaki veritabanının
yeniden açılınca kayıtları koruması, durum geçmişinin yalnızca durum değişince büyümesi, Flyway göç
kaydı (DB-04), yabancı anahtar (DB-01) ve bağlantıda kapalıysa açılışın durması, kayıt silme ve
geçmişi değiştirme girişimlerinin reddedilmesi (DB-05), çalışırken alınan yedekten geri dönüş
(DB-06), bilinmeyen biçim sürümündeki satırın okunmaması, bozuk eski bir satırın açılıştaki kesinti
denetimini durdurmaması. `CrashDurabilityTest` ayrı bir JVM'de kayıt yazdırıp süreci
`Runtime.halt` ile öldürür, bunu aynı dosyada üç kez yineler; sonunda onaylanmış her kayıt yerinde,
kimlikler boşluksuz, `PRAGMA integrity_check` ve `foreign_key_check` temiz olmalıdır.

**YB-03 üzerine not.** `SecurityIntegrationTest` uygulamanın tamamını (Spring Security filtreleri,
SQLite, sahte LLM ve sahte denetleyiciyle) açar ve isteği tarayıcının yaptığı gibi gönderir. Sınananlar:
arayüz dosyaları herkese açıkken API'nin oturum istemesi; CSRF belirteci olmadan oturum açma ve oturumla
yazma isteklerinin reddedilmesi; oturum açınca belirtecin yenilenmesi; yanlış parola ile var olmayan
kullanıcının aynı yanıtı alması; her rolün yalnızca kendi uç noktalarına erişmesi (Talep Eden onaylayamaz,
Ağ Uzmanı niyet giremez, kullanıcıları yalnızca Yönetici yönetir); iki rolü olan kullanıcının kendi
kümesini onaylayamaması (görevler ayrılığı, SRS FR-30); devre dışı bırakılan kullanıcının açık oturumunun
bir sonraki istekte kapanması ve rol değişikliğinin hemen geçerli olması; parola değiştirme ve
sıfırlama; eksik isteklerin hiçbir şeyi değiştirmeden reddedilmesi. `UserServiceTest` son etkin
yöneticinin korunmasını, parola uzunluk sınırlarını (bcrypt 72 bayt) ve kullanıcı adı kurallarını
sınar. “Düzeltme iste” senaryoları bellekte ve veritabanında koşar: gerekçenin modele gitmesi, iki
kümenin bağlanması, çeviri sürerken kümeyi başka bir kararın değiştirmesi (düzeltme kaydedilmez) ve iki
kümenin tek işlemde yazılması (biri yazılamazsa hiçbiri yazılmaz, kimlik harcanmaz).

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

## 5. Çeviri test kümesi (YB-07)

| Ölçüt | Değer |
|---|---|
| Vaka | **100** (`datasets/ceviri/beklenen-v1.json`) |
| Niyet cümlesi | **200** (vaka başına 2, `datasets/ceviri/uretilen/parti-01..04.json`) |
| Niyet türü | 88 ekleme, 12 silme |
| Beklenen durum | 84 `tamam`, 16 `belirsiz` |
| Kalıp | 9 (tam engelleme 15, tek hizmete izin 20, hizmet engelleme 15, iki yönlü engelleme 6, herkese hizmet engelleme 8, ICMP engelleme 8, silme 12, belirsiz niyet 8, bilinmeyen ad 8) |
| Cümleleri üreten model | Claude Opus 5 (`datasets/ceviri/uretilen/MODEL.txt`) |

Niyet cümleleri, `datasets/tools/niyet-uretim-istemi.md` istemiyle üretilmiştir. İstem, cümleleri
yazan modelin IntentACL'de sınanacak modelden **farklı** olmasını ister; bu koşul sağlanmıştır
(cümleler Claude Opus 5, deney yerel Ollama modelleriyle yürütülecek).

**Veri kümesinin kendi tutarlılığı her derlemede denetlenir** (`TranslationCaseFilesTest`, 7 test,
LLM gerektirmez): 100 vakanın her biri için iki cümle bulunması, kimliklerin benzersizliği, kalıp ve
tür dağılımı, silme vakalarında silinecek kuralın aktif kurallar arasında yer alması ve **her
beklenen çıktının doğrulayıcıdan geçmesi**. Son madde önemlidir: beklenen çıktının kendisi şemadan
geçmezse ölçüm sessizce bozulurdu.

### Puanlama ölçütü

Karşılaştırma `beklenen-v1.json` dosyasının kendi koyduğu iki kurala uyar: öncelikler **yalnızca
göreli sıra** olarak karşılaştırılır, gerekçe ve soru metinleri karşılaştırılmaz. Buna ek olarak
kurallar **çözülmüş** hâlleriyle kıyaslanır — adlar adreslere, hizmet adları protokol/porta çevrilir.
Böylece modelin `https` mi `443` mü, `guest_net` mi `10.0.3.0/24` mü yazdığı değil, kuralın ağda ne
anlama geldiği ölçülür.

İki kuralı **aynı önceliğe** koymak yanlış sayılır: o durumda değerlendirme sırası belirsiz kalır ve
"yalnızca S hizmetiyle erişim" anlamı bozulur.

Puanlayıcının kendisi 14 testle ayrıca sınanmıştır (`TranslationScorerTest`, LLM gerektirmez):
mutlak önceliklerin yok sayıldığı, hizmet adı ile port numarasının eşdeğer sayıldığı, ters sıranın ve
ortak önceliğin yanlış sayıldığı, durum uyuşmazlıklarının ayrıldığı doğrulanmıştır. Rapordaki
doğruluk sayısı bu araca dayandığı için aracın doğruluğu ayrıca güvence altına alınmıştır.

### Yürütme

Deney varsayılan derlemede **atlanır**; gerçek bir model gerektirir:

```
ollama serve
ollama pull qwen2.5:7b-instruct
./mvnw -pl backend -am test -Dtest=TranslationExperimentTest -Dintentacl.deney.model=qwen2.5:7b-instruct
```

Rapor `backend/target/ceviri-raporu/` altına iki dosya olarak yazılır: `ceviri-raporu.md` (özet
çizelgeler) ve `ceviri-sonuclari.json` (her denemenin ham kaydı — SRS FR-13).

**Model seçimi.** Geliştirme makinesinde 8 GB VRAM bulunmaktadır; 7–8B bir model buraya sığar.
İndirme boyutları yaklaşık olarak şöyledir:

| Model | Boyut | Not |
|---|---:|---|
| `qwen2.5:7b-instruct` | ~4,7 GB | Varsayılan tercih; JSON üretiminde 7B sınıfının güçlülerinden |
| `qwen2.5:3b-instruct` | ~1,9 GB | Bant genişliği kısıtlıysa; doğruluğun düşmesi beklenir |
| `llama3.1:8b` | ~4,9 GB | Karşılaştırma için ikinci model (YB-16) |

Deney birden çok modelle yinelenirse her koşunun raporu ayrı klasöre alınmalıdır
(`-Dceviri.rapor.dizini=...`); rapor dosyası model adını zaten içerir.

### Ölçülen sonuç (14.12.2026)

Deney, yerel Ollama 0.40.22 üzerinde `qwen2.5:7b-instruct` ile yürütülmüştür. Makine: RTX 3070
Laptop (8 GB VRAM), sıcaklık 0, en fazla iki yeniden deneme, bağlam penceresi 4096 belirteç
(en uzun istem 2144 belirteç — kırpılma olmamıştır).

| İstem | Doğruluk | Ortanca gecikme | Sağlayıcı hatası |
|---|---:|---:|---:|
| v1 | %65,5 (131/200) | 2570 ms | 7 |
| v2 | %68,5 (137/200) | ~2600 ms | 0 |
| v3 | %63,5 (127/200) | ~2600 ms | 1 |
| v3, aynı istemle ikinci koşu | %62,0 (124/200) | ~2600 ms | — |
| v4 + `islem` alanı | %73,5 (147/200) | 2928 ms | 0 |

### İkinci model ve kendi içinde çelişen çeviriler (20.12.2026)

Aynı makinede, aynı 200 cümleyle, Deneyler ekranındaki deney hizmeti üzerinden:

| Model | İstem | Doğruluk | `tek_hizmete_izin` | Yeniden istenen cümle | Ortanca gecikme | Token |
|---|---|---:|---:|---:|---:|---:|
| `qwen2.5:7b-instruct` | v4 (tekrar) | %74,0 (148) | 2/40 | 7 | 3575 ms | 406 892 |
| `llama3.1:8b` | v4 | %70,0 (140) | 2/40 | 5 | 3228 ms | 363 397 |
| `qwen2.5:7b-instruct` | v5 | %75,5 (151) | 5/40 | 32 | 3218 ms | 504 540 |
| `qwen2.5:7b-instruct` | v6 | %84,0 (168) | 22/40 | 32 | 3541 ms | 466 835 |
| `llama3.1:8b` | v6 | %85,0 (170) | 32/40 | 42 | 4014 ms | 443 669 |
| `qwen2.5:7b-instruct` | v7 | %84,0 (168) | 22/40 | 45 | 4239 ms | 523 309 |
| `llama3.1:8b` | v7 | %87,0 (174) | 36/40 | 50 | 7488 ms* | 470 841 |
| **`qwen2.5:7b-instruct`** | **v8 (kullanılan, 21.12.2026)** | **%89,0 (178)** | 32/40 | 45 | 4559 ms | 498 409 |
| **`llama3.1:8b`** | **v8 (kullanılan, 21.12.2026)** | **%86,5 (173)** | 35/40 | 50 | 3952 ms | 473 351 |

\* Bu koşu sırasında aynı makinede derleme ve kod incelemesi çalışıyordu; gecikme karşılaştırılamaz.

Sağlayıcı hatası bütün koşularda 0'dır. Bulgular:

- **v4 yeniden üretildi:** qwen 17.12.2026'da %73,5, bugün %74,0 (1 cümle; hata payı içinde).
- **İki modelin ortak hatası:** `tek_hizmete_izin` iki modelde de 2/40. Model izin ve ret kurallarını
  doğru yazıyor ama ret kuralına daha büyük öncelik veriyor; izin hiç çalışmaz. İstemde açıkça
  yazmasına karşın oluyor. Çatışma denetleyicisi bunu gölgeleme olarak yakalıyor ve onayı engelliyordu,
  yani hatalı kural ağa gitmiyordu, ama uzmana gereksiz iş çıkıyordu.
- **v5:** çevirinin kendi kuralları birbirini gölgeliyorsa (ya da aynı öncelikte çelişiyorsa) yanıt
  nedeniyle birlikte modele geri gönderildi (`SelfConsistency`). Kazanç 3 cümle, hata payı içinde; qwen
  üç denemede de aynı yanıtı verdi. Token %24 arttı. Soyut açıklama küçük modelde işe yaramadı.
- **v6:** geri bildirim somut düzeltmeyi de söyler ("1. kuralın oncelik değerini 1110 yap; başka alanı
  değiştirme, kural çıkarma"). qwen +20, llama +30 cümle; **iki modelde de önceden doğru olan hiçbir
  cümle bozulmadı** ve öteki kalıpların sonuçları değişmedi. Kural kendiliğinden düzeltilmez: dar kuralı
  öne almak bir izni etkinleştirir, yani erişim açar; bu karar modelin yeni yanıtına ve uzmana kalır.
- **Model karşılaştırması:** v4'te qwen 8 cümle önde (hata payının üstünde); v6'da fark 2 cümle, yani
  ikisi ölçüm duyarlığında eşittir. llama silme (14/24 – 16/24) ve iki yönlü engellemede (9/12 – 12/12)
  zayıf, tek hizmete izinde güçlü. İki model 153 cümlede birlikte doğru, 15 cümlede birlikte yanlış.
- **Kalan en büyük hata:** `tek_hizmete_izin` cümlelerinde modelin yalnızca izin kuralını yazıp
  "geri kalanı engelle" kuralını hiç yazmaması (qwen 11, llama 4 cümle). Ağın varsayılanı izin olduğu
  için böyle bir kural hiçbir şeyi değiştirmez. **v7** bunu denetleyip tarifle geri gönderdi: llama
  +4 cümle, qwen hiç değişmedi (tarifi yok saydı). **v8** eklenecek ret kuralını hazır JSON olarak verir:
  qwen v6'ya göre +10 cümle, hiç kayıp yok; llama v7'ye göre −1 cümle (hata payı içinde; model hazır
  kuralı ekleyip yanındaki izin kuralını bozdu). Ayrıntı: `OKU.md`, "v7" ve "v8" bölümleri.

### Sınama kümesi: yansız ölçüm (21.12.2026)

Aşağıdaki "Yöntem sınırlaması"nı gidermek için ayrı bir sınama kümesi hazırlandı (`datasets/sinama/`):
40 yeni vaka, 120 cümle (her vakada iki İngilizce, bir Türkçe). Cümleleri, geliştirme kümesini yazandan
farklı bir model (OpenAI GPT, Codex üzerinden) yazdı; eski kümedeki hiçbir kalıp–kaynak–hedef–hizmet
birleşimi tekrar edilmedi. Beklenen çıktılar ekipçe tek tek okundu; ikinci bir bağımsız okumadan sonra
ölçümden **önce** 22 cümle netleştirildi ve küme commit'lenerek donduruldu. Küme istem ayarında hiç
kullanılmadı ve kullanılmayacak.

| | qwen2.5:7b-instruct | llama3.1:8b |
|---|---:|---:|
| **Sınama kümesi (120)** | **%80,0** (%72,0–86,2) | **%84,2** (%76,6–89,6) |
| Geliştirme kümesi (200) | %89,0 | %86,5 |
| İngilizce / Türkçe | %78,8 / %82,5 | %82,5 / %87,5 |
| Vaka düzeyi (üç cümle de doğru) | %62,5 | %65,0 |
| Yeniden denemesiz doğru | %65,8 | %65,0 |
| `belirsiz_niyet` | 0/9 | 3/9 |

- qwen'in geliştirme kümesindeki %89,0'ı sınama aralığının dışında kalıyor: istem o kümeye kısmen uydurulmuş.
  llama'nın farkı aralık içinde.
- Türkçe isteklerde belirgin bir düşüş yok (Türkçe cümleler daha kısa olduğu için kontrollü bir dil
  karşılaştırması değildir).
- En büyük zayıflık: bağlam dışı bir şeye atıf yapan belirsiz isteklerde model soru sormak yerine makul bir
  ad seçip kural yazıyor. Bu kurallar çakışma denetiminden ve uzman onayından yine geçer.
- Bilinmeyen adlar 9/9 yakalandı, ama çoğunu modelden sonra **doğrulayıcı** yakaladı (model kendisi qwen 1,
  llama 0). Bu, LLM çıktısına güvenmeyen mimarinin ölçülmüş bir katkısıdır.
- Ayrıntı ve hata dökümü: `datasets/sinama/OKU.md`.

Raporların tamamı ve her denemenin ham kaydı: `datasets/ceviri/sonuclar/`. Çözümleme ve kalıp
kırılımı aynı klasördeki `OKU.md` dosyasındadır.

**Hata payı.** Son iki satır aynı istemin iki koşusudur ve aralarında **3 cümle** fark vardır.
Sıcaklık 0 olmasına karşın koşular birebir yinelenmiyor (GPU'da kayan nokta işlem sırası). Bu yüzden
200 cümlede ±3 cümleden (±%1,5) küçük farklar bulgu sayılmamalıdır. Bu ölçüm yapılmadan sürümler
karşılaştırılamazdı.

**Yöntem sınırlaması — raporda gizlenmemelidir.** İstem sürümleri, aynı 200 cümlede ölçülen
hatalara bakılarak yazıldı ve kullanılacak sürüm yine aynı kümedeki sonuca göre seçildi. Ayrı
bir sınama kümesi tutulmadığı için %89,0 ve %86,5 (v6 için %84,0 ve %85,0, v4 için %74,0) **yansız bir doğruluk tahmini değildir** (21.12.2026'dan beri yansız sayı sınama kümesinden gelir, yukarıda);
kümeye uydurulmuş olabilir. v6'nın denetimi iki kuralın anlamından çıkar ve kümeye özgü metin içermez,
ama ne zaman ekleneceğine yine bu kümedeki hatalara bakılarak karar verildi. Rapora "bu istem bu küme
üzerinde %89,0 doğruluk gösterdi" biçiminde, kümenin istem
yazımında kullanıldığı belirtilerek yazılmalıdır. Yansız tahmin için vakaların bir bölümü ayrılıp
istem yazımında hiç kullanılmamalıdır.

### İkinci sınama kümesi ve istem v9 (21.12.2026)

Birinci sınama kümesinin bulgusu (belirsiz isteklerde model soru sormuyor) istemi değiştirdi: v9 sistem
iletisine "modele verilmemiş bir bilgiye (e-posta, destek kaydı, 'o sunucu') atıf yapan istek belirsizdir"
maddesini ekler. Birinci küme böylece "görülmüş" sayıldığı için v9'u ölçmek üzere **ikinci bir sınama
kümesi** yazıldı (`datasets/sinama2/`, 40 vaka, 120 cümle). Kümeyi Codex yazdı; istem dosyası ona verilmedi.
Proje ekibi ve ayrı bir Codex oturumu ölçümden önce inceledi (118 uygun, 2 tartışmalı, düzeltildi); küme
ölçümden önce commit'lendi. Aynı kümede hem v8 hem v9 ölçüldü.

| | qwen v8 | qwen v9 | llama v8 | llama v9 |
|---|---:|---:|---:|---:|
| **İkinci sınama kümesi (120)** | %65,0 | **%68,3** | %72,5 | **%76,7** |
| v9'un düzelttiği / bozduğu cümle | | 8 / 4 (p = 0,39) | | 8 / 3 (p = 0,23) |
| Belirsiz istek: dış bilgiye atıf (9) | 3 | 6 | 7 | 8 |
| Belirsiz istek: kendi içinde eksik (9) | 1 | 1 | 2 | 2 |
| Silme (15) | 4 | 3 | 6 | 6 |
| Geliştirme kümesi (200) | %89,0 | %87,5 | %86,5 | %89,0 |

Sonuçlar:

1. **v9 iki modelde de biraz daha iyi, ama fark anlamlı değil** (aynı cümlelerde McNemar kesin sınaması).
   Kazanç, v9'un hedeflediği "dış bilgiye atıf" isteklerinde toplanıyor. Kendi içinde eksik isteklerde
   ("riskli hizmetleri kapat", "lab_net'teki bazı bilgisayarlar") hiçbir istem işe yaramadı.
2. **v9 geliştirme kümesinde bir şey bozmadı** (farklar gürültü düzeyinde). qwen'in genel belirsiz
   isteklerde 13/16'dan 10/16'ya inmesi tek uyarı işaretidir.
3. **İkinci küme birinciden zor; yansız doğruluk kümenin bileşimine bağlı.** Aynı v8 istemiyle %80 → %65
   (qwen) ve %84 → %73 (llama). Fark belirsiz isteklerden (18 cümle) ve silmeden geliyor.
4. **Silme en zayıf işlem** (iki model ve iki istemde %20–40). Aynı kaynak–hedef çifti için birden çok
   kural varken model doğru kuralı bulup kopyalayamıyor. Bu bir istem sorunu değil, küçük modelin kesin
   arama ve kopyalama işindeki zayıflığıdır; çözümü eşleştirmenin koda verilmesidir (aynı gün yapıldı: aşağıda, istem v10).
5. **Doğrulayıcının yakalayamadığı tahmin.** Envanterde olmayan "güvenlik kamerası" için qwen bir cümlede
   `web_server`'ı hedef yazdı. Ad envanterde olduğu için doğrulayıcı geçer; böyle bir kural ancak uzman
   onayında yakalanır.

İstem bundan sonra değiştirilmeyecek: her değişiklik yeni bir sınama kümesi gerektiriyor ve v8 → v9'un
kazancı ölçülebilir sınırın altında kaldı (silmenin yeniden tasarımı bu karardan bilinçli bir sapmadır, aşağıda). Raporlar `datasets/sinama2/sonuclar/` ve
`datasets/ceviri/sonuclar/*-istem-v9.*` altında, ayrıntı `datasets/sinama2/OKU.md`'dedir.

### Silmenin yeniden tasarımı ve istem v10 (21.12.2026)

İkinci sınama kümesinde silme iki modelde de %20–40'ta kalmıştı. Hata biçimleri: kural ağda olduğu hâlde
"listede yok" demek, aynı kaynak–hedef çiftindeki yanlış satırı seçmek, fazladan kural silmek, silmeyi
ekleme sanmak. Ortak neden, modelden listedeki bir satırı bütün alanlarıyla birebir kopyalamasının
istenmesiydi. Küçük modeller bu kesin arama ve kopyalama işinde zayıf. Silme iki yoldan yeniden tasarlandı:

1. **LLM'siz kaldırma.** Ağ ekranındaki her kuralın yanında **Kaldır** düğmesi var
   (`POST /api/change-sets/removal`). Uzman gerekçeyi yazar, sistem kuralın bütün anahtarlardaki
   kopyalarını silen bir küme oluşturur. Bu küme çakışma denetiminden ve onaydan her küme gibi geçer;
   görevler ayrılığı da geçerlidir. Denetim kaydına `KALDIRMA_ISTENDI` yazılır.
2. **Tarifle silme (istem v10).** Model silinecek kuralı kopyalamaz, tarif eder. Kaynak ve hedef zorunlu;
   eylem, protokol ve port yalnızca kullanıcı söylediyse yazılır, öncelik ve gerekçe hiç gerekmez.
   Eşleştirmeyi doğrulayıcı yapar (`IrValidator.resolveDeleteTargets`): yazılan her alan tutmalı,
   yazılmayan alan jokerdir. Uyan kural yoksa ya da birden çok kural uyuyorsa **model yeniden denenmez**;
   kullanıcıya aday kuralları listeleyen bir soru sorulur. Ara temsil şeması da buna göre değişti: silme
   kuralında yalnızca `kaynak` ve `hedef` zorunludur.

Bu, "istem bundan sonra değiştirilmeyecek" kararından bilinçli bir sapmadır. Gerekçe: bir istem ayarı
değil, silmenin tasarım değişikliği. Etkisi, v10 yazıldıktan sonra yazdırılıp ölçümden önce dondurulan
**üçüncü sınama kümesiyle** (`datasets/sinama3-silme/`, yalnız silme, 20 vaka, 60 cümle) ölçüldü:

| Üçüncü sınama kümesi (60) | qwen v9 | qwen v10 | llama v9 | llama v10 |
|---|---:|---:|---:|---:|
| **Toplam** | %38,3 | **%71,7** | %23,3 | **%86,7** |
| Düzelen / bozulan, McNemar | | 24 / 4, p = 0,0002 | | 40 / 2, p < 0,0001 |
| Tek kural silme (30) | 6 | 21 | 8 | 28 |
| Uyan kural yok, soru beklenir (12) | 8 | 11 | 1 | 12 |
| Birden çok aday, soru beklenir (9) | 5 | 4 | 1 | 7 |
| Cümle başına deneme / ortanca süre | 1,7 / 4,0 sn | 1,0 / 2,5 sn | 2,0 / 8,1 sn | 1,0 / 1,9 sn |

Silmede fark iki modelde de büyük ve anlamlı. v9'da llama'nın 21 cümlesi hiç çevrilemiyordu (her denemede
kuralı biraz farklı kopyalıyordu); v10'da bu hata yok. Kalan hatalar `datasets/sinama3-silme/OKU.md`'de
türlerine göre sayıldı. Riskli olanların ortak noktası, modelin kullanıcının söylemediği bir ayrıntıyı
(port, eylem) yazmasıdır. Doğrulayıcı yazılanı doğru kabul ettiği için bunu yakalayamaz; uzman onayı ve
etki özeti son güvencedir. qwen'in bir cümlede "izin veren kuralı sil" isteğini ret kuralı diye okuyup bir
engeli kaldırmayı önermesi bunun örneğidir.

**Eklemelere yan etkisi.** v10 yalnızca silme maddesini değiştirdi, ama ikinci sınama kümesinde
eklemeler de oynadı:

| İkinci sınama kümesi (120) | qwen v9 | qwen v10 | llama v9 | llama v10 |
|---|---:|---:|---:|---:|
| **Toplam** | %68,3 | %70,8 | %76,7 | %70,8 |
| Düzelen / bozulan, McNemar | | 14 / 11, p = 0,69 | | 13 / 20, p = 0,30 |
| Silme (15) | 3 | **12** | 6 | **15** |
| Tek hizmete izin (24) | 18 | 17 | 22 | **8** |
| İki yönlü engelleme (9) | 9 | 6 | 6 | 4 |

Toplam farklar anlamlı değil, ama llama'nın "yalnızca X'e izin ver" isteklerinde 22/24'ten 8/24'e düşmesi
açık bir gerileme. Model ret kuralını yazmayı bırakıyor ya da izin yerine ret yazıyor. Olası neden,
silme maddesindeki "yazma", "ekleme", "dokunma" yasaklarının eklemelere de uygulanması. Aynı istem ve aynı
cümlelerle yalnızca envanter büyütülünce (aşağıda) llama'nın bu kalıptaki sonucu 16/24'e çıktı. Yani
llama'nın bu kalıptaki davranışı istem bağlamına çok duyarlı ve tek ölçüm yanıltıcı olabilir. İstem
değişikliklerinin yerel olmadığı dersi (aşağıda, "En önemli bulgu") burada yeniden görüldü.

**Envanter büyüyünce.** Aynı 120 cümle, aynı istem v10, şirket ölçeğindeki 58 nesnelik envanterle
(`datasets/buyuk-envanter/`; istem ortanca 2.282 tokendan 2.839 tokena uzadı): qwen %70,8 → %64,2
(4 düzelen / 12 bozulan, p = 0,08), llama %70,8 → %72,5 (p = 0,81). qwen'in hataları yeni bir adın
(`finance_net`) karışması, hedefin `any`'ye genişlemesi ve iki engelleme isteğinin silme sanılmasıydı.
Ayrıntı: `datasets/buyuk-envanter/OKU.md`.

**Gerilemenin denetlenmesi ve istem kararı.** İkinci küme gerilemeyi gösterdiği için artık "görülmüş"
sayıldı. Bundan sonraki her karar geliştirme kümesiyle (istemin ayarlandığı küme, analiz serbest)
verildi. Etki, v10 ölçüldükten sonra yazdırılıp **ölçümden önce dondurulan** dördüncü sınama kümesiyle
(`datasets/sinama4/`, 40 vaka, 120 cümle, cümlelerin üçte biri Türkçe) yalnızca raporlandı.

| Geliştirme kümesi (200) | qwen v9 | qwen v10 | llama v9 | llama v10 |
|---|---:|---:|---:|---:|
| **Toplam** | %87,5 | %89,5 | %89,0 | **%81,0** |
| Düzelen / bozulan, McNemar | | 11 / 7, p = 0,48 | | 6 / 22, **p = 0,004** |
| Silme (24) | 16 | 21 | 16 | 21 |
| Tek hizmete izin (40) | 34 | 31 | 33 | **16** |

Geliştirme kümesi llama'daki gerilemeyi doğruladı ve bu kez anlamlı çıktı. Bozulan 22 cümlenin 17'si
"yalnızca X'e izin ver" cümlesi. Yanıtlar incelendiğinde llama'nın v10'da izin kuralına 1000, genel rete
1100 verdiği görüldü. Doğrulayıcı bunu yakalayıp somut düzeltme gönderiyor; v9'da model ikinci denemede
düzeltirken v10'da üç denemede de düzeltemiyor. Son denemede sorun uyarı olarak kalıyor ve kural kümesi
gölgeleme uyarısıyla uzmana gidiyor (tasarım gereği: kümeyi çakışma denetimi ve uzman onayı yine görür).

İki aday denendi:

1. **v11 adayı:** silme maddesinin başına "bu madde yalnızca silme istekleri içindir; kural eklenen
   isteklerde her alanı yaz" eklendi. Geliştirme kümesinde llama %81,0'da kaldı (tek hizmete izin 16/40).
   Hiç etkisi yok; aday elendi, başka kümede ölçülmedi.
2. **v9 istemi + yeni eşleştirici:** doğrulayıcının tarifle eşleştirmesi, istemi v9'a döndürünce de işe
   yarar mı? Karar kuralı sonuç görülmeden yazıldı: silme kümesinde v10'dan en çok ~10 puan düşükse bu
   aday seçilecekti. Üçüncü kümede qwen %40,0, llama %41,7 çıktı (v10: %71,7 ve %86,7). Neden: v9 istemi
   modelden bütün alanları yazmasını istiyor; model bilmediği önceliği ya da portu uyduruyor, eşleştirici
   de yazılan her alanın tutmasını beklediği için "böyle bir kural yok" diye soruyor (qwen'de 17, llama'da
   13 cümle). Kazancı sağlayan eşleştirici değil, "bilmediğini yazma" talimatı.

Karar: **v10 kalır.** Dördüncü sınama kümesi (karar için kullanılmadı) bedeli bağımsız olarak gösteriyor:

| Dördüncü sınama kümesi (120) | qwen v9+eşl. | qwen v10 | llama v9+eşl. | llama v10 |
|---|---:|---:|---:|---:|
| **Toplam** | %70,0 | **%72,5** (64–80) | %73,3 | **%69,2** (60–77) |
| v9 → v10 düzelen / bozulan, McNemar | | 15 / 12, p = 0,70 | | 13 / 18, p = 0,47 |
| Silme (18) | 4 | **16** | 6 | **15** |
| Tek hizmete izin (24) | 21 | **15** | 21 | **11** |
| İki yönlü engelleme (12) | 9 | 8 | 8 | 4 |
| Belirsiz niyet (15) | 2 | 1 | 5 | 5 |
| İngilizce / Türkçe (v10) | | 62/80 / 25/40 | | 55/80 / 28/40 |
| Üç cümlesi de doğru vaka (v10) | | 20/40 | | 19/40 |

(İkinci kümede de v10 ile qwen Türkçe 25/40, İngilizce 60/80; llama 28/40 ve 57/80. Birinci kümede
görülen "Türkçede düşüş yok" bulgusu qwen için sonraki kümelerde tekrarlanmadı; 40 cümleyle fark kesin
değil, ama iki kümede aynı yönde.)

Toplamda iki istem arasında anlamlı fark yok; v10 hatayı silmeden "yalnızca X'e izin ver" isteklerine
taşıyor. Bu ödünleşim bu kez qwen'de de görüldü. v10'un tercih edilme gerekçeleri:

- Silmede v9'un kaybı çok büyük (dördüncü kümede 9–12 cümle); tek hizmete izindeki kayıp 6–10 cümle.
- Tek hizmete izin hataları da zararsız değil. Dördüncü kümede en sık hata, genel ret kuralının eksik ya
  da dar yazılması (qwen 8, llama 5 cümle). Varsayılan politika izin olduğundan bu, erişimi **istenenden
  geniş** bırakır. Ama bu 13 cümlenin 9'unda doğrulayıcı "izin kuralı hiçbir trafiği değiştirmiyor"
  uyarısını kümeye ekledi; uzman onay ekranında bunu görür. Öncelik ters ve yalnız genel ret hataları
  ise erişimi istenenden dar bırakır.
- v9'da llama silme cümlelerinin üçte birini hiç çeviremiyordu (üç denemeyi tüketiyordu); v10'da bu yok
  ve silme yanıtlarının ortanca süresi 1,6–4 kat kısa.

Ama bu bir ölçüm değil, değerlendirmedir. Silme için LLM'siz Kaldır düğmesi de bulunduğundan, tek
hizmete izni koruyan bir v12 denenmeye değer. Bu yapılmadı: dördüncü küme de artık görüldüğü için v12
yeni bir sınama kümesi gerektirir. Raporlar `datasets/ceviri/sonuclar/*-istem-v10.*` ve
`*-istem-v11-aday.*`, `datasets/sinama3-silme/sonuclar/` ve `datasets/sinama4/sonuclar/` altında.

### En iyi istemde bile zayıf kalan kalıplar

| Kalıp | v2 | v4 | Hata biçimi |
|---|---:|---:|---|
| `tek_hizmete_izin` | %10,0 | %5,0 (40 cümle) | İzin ve ret kurallarının öncelik sırası ters; izin kuralı hiç değerlendirilmez, hizmet de engellenir |
| `silme` | %8,3 | **%66,7** (24 cümle) | v4'te teknik cümlelerin 12/12'si doğru; kalan hatalar gündelik "...again" cümlelerinde yeni izin kuralı yazılması |
| `belirsiz_niyet` | %87,5 | %81,3 (16 cümle) | v1'de %18,8 idi; kalan cümlelerde hâlâ kural uyduruluyor |

**17.12.2026 notu:** aşağıdaki tasarım boşluğu giderildi. Ara temsile `"islem": "ekle" | "sil"`
alanı eklendi; `silme` kalıbı %8,3'ten %66,7'ye çıktı. Ayrıntı: `datasets/ceviri/sonuclar/OKU.md`,
"v4" bölümü. Silme niyetinin korunan akışa etkisi de artık çakışma denetiminde (`DeletionImpactCheck`).

`silme` kalıbındaki başarısızlığın bir bölümü **tasarım boşluğundan** kaynaklanıyor olabilir: ara
temsilde bir kuralın eklenmek mi silinmek mi istendiğini belirten alan yoktur (`durum` ve `kurallar`
dışında alan bulunmaz). Model "bu kuralı sil" diyemiyor, yalnızca kural listeleyebiliyor. SRS FR-14
silme niyetlerinde eşleşen aktif kuralların belirlenmesini istediğine göre, şema bu ayrımı ifade
edebilmelidir. **Bu, danışman ve ekip arkadaşıyla konuşulması gereken bir SRS/SDD konusudur.**

### En önemli bulgu: istem düzenlemelerinin etkisi yerel değil

v3, v2'nin iki maddesini (4 ve 7) değiştirmek için yazıldı; belirsizlik listesine (madde 8) hiç
dokunulmadı. Buna rağmen `belirsiz_niyet` %87,5'ten %50'ye, `iki_yonlu_engelleme` %91,7'den %50'ye
düştü. Yinelenebilirlik ölçümü bu düşüşlerin gürültü olmadığını gösteriyor (o iki kalıp tekrar
koşusunda hiç oynamadı).

Yani istem, maddeleri tek tek iyileştirilebilecek bir liste gibi davranmıyor. Küçük bir modelle
çalışırken her istem değişikliği **bütün küme üzerinde yeniden ölçülmelidir**; bir maddeyi düzeltip
"bu kalıp düzeldi" demek yanıltıcıdır.

### Ölçüme etki edebilecek açık bir değişken

İstem şablonu (`v1`) Türkçedir ve ara temsilin alan adları şemadan ötürü Türkçedir; buna karşılık
niyet cümleleri İngilizcedir (`niyet-uretim-istemi.md` böyle istemektedir). Model, Türkçe yönergeyle
İngilizce bir isteği Türkçe alan adlarına çevirmektedir. Küçük yerel modellerde bu, başarımı
düşürebilir. Şablonun İngilizce bir `v2` sürümü yazılıp aynı 200 cümlede karşılaştırılabilir; istem
sürümü her denemeyle kaydedildiği için iki koşu doğrudan karşılaştırılabilir. Bu karşılaştırma
YB-16'nın doğal bir parçasıdır. Hangisinin daha iyi olduğu **ölçülmeden** varsayılmamalıdır.

## 6. Gerçek denetleyiciye karşı entegrasyon sınamaları (YB-12)

10.12.2026, sanal makinede Ryu 4.34 çalışırken, 3 sınamanın 3'ü geçti:

| Sınama | Doğruladığı |
|---|---|
| Hazırlık yinelenebilir | Modül etkinleştirme ve varsayılan politika kuralı; ikinci çağrıda kural yeniden eklenmiyor (SDD Çizelge 4.2) |
| Uygula–listele–sil | SRS 3.1'deki iki kural uygulandı, denetleyiciden geri okundu, içerik anahtarıyla eşleşti, ters sırada silindi |
| Olmayan kuralı silme | Hata olarak bildiriliyor (Ryu bu durumda HTTP 200 içinde `result: failure` döner) |
| 10 kuralın uygulanma süresi | 21.12.2026'da eklendi ve geçti: 10 kurallık küme 155 ms'de uygulandı (NFR-PER-03, 11. bölüm); kurallar sonunda silinir |

Aynı gün 9 anahtarlı ağda da koşuldu (7.8). Sınamalar tek anahtar varsaydığı için ilk koşuda ikisi
düştü; anahtar sayısını ağdan okuyacak biçimde düzeltildiler ve 4/4 geçti (10 kural, 9 anahtar: en kötü 200 ms).

Çalıştırma: `.\mvnw.cmd -pl backend -am test -Dtest=RyuIntegrationTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"`

## 7. Ağ üzerinde elle yürütülen denetimler

12.12.2026, Ryu + Mininet çalışırken. Ayrıntılı tablolar: `docs/ryu-deneme-notlari.md` 7. bölüm.

| Grup | Denetim | Geçen |
|---|---:|---:|
| 7.1 Temel (modül kapalı/açık/varsayılan kural) | 3 | 3 |
| 7.2 Kurallar uygulandıktan sonra | 7 | 7 |
| 7.3 Ret kuralları kaldırıldıktan sonra | 4 | 4 |
| 7.4 Negatif (hatalı girdi, engelleyici çakışma, erişilemezlik) | 6 | 6 |
| **Toplam** | **20** | **20** |

### 7.5 Uçtan uca deneme: arayüz, kalıcılık ve gerçek ortam (17.12.2026)

Gerçek Ryu (sanal makine, 127.0.0.1:8080) ve yerel Ollama (`qwen2.5:7b-instruct`, istem v4) ile,
arka uç `java -jar` ile 8081'de çalışırken. Bu denemeler 20'lik toplama katılmamıştır; elle
yürütülmüş kabul denemeleridir.

| # | Adım | Gözlenen |
|---|---|---|
| 1 | Arayüzden “Block all traffic from the guest network to the database server.” çevrildi | Küme #1 onay bekliyor; kural `guest_net → db_server`, ret, öncelik 1000; çakışma yok |
| 2 | Ayrıntı ekranında onaylandı | `APPLIED`; Ryu'da `0000000000000001/6`; durum geçmişi onay bekliyor → uygulanıyor → uygulandı |
| 3 | “Nobody should be able to SSH into the web server.” çevrildi | `BLOCKED`; korunan akış ihlali kırmızı, onay düğmesi yok |
| 4 | Türkçe gerekçeyle reddedildi | `REJECTED`; gerekçe bozulmadan saklandı |
| 5 | “Remove the rule that blocks all traffic from guest_net to db_server.” çevrilip onaylandı | Silme işlemi `0000000000000001/6`'ya bağlandı; uygulandı; Ryu'da yalnızca varsayılan kural kaldı |
| 6 | (H2 ile) Süreç birkaç kez zorla öldürülüp açıldı | **Hata:** son oturumda oluşturulan küme kayboldu, dosyada yabancı anahtar dizini tablodan ayrışmıştı (bkz. 9. madde, 16. hata) |
| 7 | (SQLite ile, REST) Küme oluşturuldu, süreç zorla öldürüldü, açıldı; bu iki tur yinelendi | İki küme de duruyordu (#1, #2) |
| 8 | (SQLite) Kümeler onaylanıp Ryu'ya yazıldı, biri reddedildi, silme niyetiyle kural kaldırıldı | Hepsi beklendiği gibi; durum geçmişinde “uygulandı” zamanı “uygulanıyor”dan sonra |
| 9 | (SQLite) Uygulama çalışırken `POST /api/admin/backup` | `backend/data/yedekler/` altında 36 KB'lık tutarlı kopya |
| 10 | (Roller) Talep Eden (`ayse`) arayüzden oturum açıp “Guests must not be able to ping the web server.” girdi | Küme #1 onay bekliyor; ayrıntıda onay/ret düğmeleri ve Kullanıcılar sekmesi yok |
| 11 | Ağ Uzmanı (`uzman`) “Lab ağı da web sunucusuna ping atamasın” gerekçesiyle düzeltme istedi | Model ikinci kuralı (`lab_net → web_server`, icmp, ret) ekledi; #1 “Düzeltme istendi”, #2 onay bekliyor, ikisi birbirine bağlı; sayfa kendiliğinden #2'ye geçti |
| 12 | #2 onaylandı | `APPLIED`; Ryu'da iki kural (`/8`, `/9`) |
| 13 | İki rolü olan kullanıcı (`ikisi`) iki kuralı kaldıran silme niyetini girdi ve kendisi onaylamaya çalıştı | Arayüzde onay düğmesi yerine görevler ayrılığı uyarısı; API'den denemesi 403 |
| 14 | Başka bir uzman onayladı | İki kural silindi; Ryu'da yalnızca varsayılan kural kaldı |
| 15 | Yönetici rolüyle Kullanıcılar ekranı açıldı; çıkış yapıldı | Roller, durum, parola belirleme görünür; çıkıştan sonra giriş ekranı, API 401 |
| 16 | (Ağ ekranı) “Block all traffic from the guest network to the database server.” onaylandı; ayrıca Ryu'ya `curl` ile elle bir kural eklendi | Özet “2 kural · 1 anahtar · 1 tanesi IntentACL değişiklik kümelerinden, 1 tanesi dışarıdan”; uygulamanın kuralında “Küme #1”, niyet metni, giren (ayse) ve onaylayan (uzman); elle eklenende “IntentACL dışından”. Süzgeç “Yenile”den sonra korunur |
| 17 | Elle eklenen kural silindi; uygulamanın kuralı silme niyetiyle kaldırıldı | Ağ ekranı boş; Ryu'da yalnızca varsayılan kural |
| 18 | (18.12.2026, elle deneme) Ping kuralı ağdayken “Guests must not be able to reach the web server.” girildi; uzman “Sadece HTTP (80) engellensin, diğer erişimler açık kalsın” gerekçesiyle düzeltme istedi | **Hata:** yeni çeviri iki kural içeriyordu: istenen `tcp 80` (1010) ve gerekçeye aykırı “genel erişimi engeller” `tcp` bütün portlar (1000). İkincisi birinciyi kapsadığı için yalnızca “Gereksizlik” uyarısı çıktı; onayda ikisi de ağa yazıldı (bkz. 9. madde, 25. hata) |
| 19 | “Remove the rule that blocks ping from guest_net to web_server.” onaylandı | **Gözlem:** model ICMP kuralı yerine aynı öncelikteki `tcp` bütün portlar kuralını seçti (gerekçesinde “ping engeli kaldırılır” yazmasına rağmen) ve o silindi. Seçilen kural ağda bulunduğu için doğrulama bunu yakalayamaz; silinecek kural ayrıntı ekranında açıkça gösterilir ve son karar uzmanındır. Modelin bir sınırlılığı olarak kaydedildi. 20.12.2026'dan beri ayrıntı ekranındaki etki özeti bu durumda uyarır: niyette “ping” geçiyor ama hiçbir kural ICMP'ye dokunmuyor |
| 20 | (20.12.2026, Yönetici) Envanteri düzenle ekranında `printer` (host, 10.0.4.50) eklendi | Sürüm #1 kaydedildi; denetim kaydında “Envanter değişti: eklendi: printer”. Aynı sürüme dayanan ikinci kayıt 409 ile reddedildi |
| 21 | “Misafir ağı yazıcıya hiç erişemesin” girildi | Model yeni adı hemen kullandı: `guest_net → printer`, ret, bütün trafik; etki özeti “1 yeni engel.” |
| 22 | Başka bir uzman onayladı | `APPLIED`; kural Ryu'da, Ağ ekranında hedef `printer` adıyla ve kaynağı küme #2 olarak görünüyor |
| 23 | “Misafir ağının yazıcıya erişim engelini kaldır” girilip onaylandı | Silme işlemi doğru kurala bağlandı; etki özeti “Engel kaldırılır: … Bu trafiğe artık altındaki kurallar (yoksa varsayılan izin) uygulanır.”; Ryu'da kural kalmadı |
| 24 | Envanterden korunan akışın kullandığı `mail_server` silinip kaydedilmeye çalışıldı | Reddedildi, envanter değişmedi; ileti ilk sürümde dosya yolu ve “Geçersiz IPv4 adresi” diyordu (bkz. 9. madde, 31. hata) |

### 7.6 Ayarlar ve deney ekranı (20.12.2026)

Yerel Ollama (`qwen2.5:7b-instruct`) ile, arka uç ayrı bir veritabanıyla 8083'te çalışırken. Elle
yürütülmüş kabul denemeleridir; toplama katılmamıştır.

| # | Adım | Gözlenen |
|---|---|---|
| 1 | Yönetici Ayarlar ekranını açtı, “Sağlayıcıdaki modelleri getir”e bastı | Ollama'daki model listelendi; kaynak “application.properties dosyasından” |
| 2 | Zaman aşımı 60'tan 90 saniyeye çıkarılıp kaydedildi | Sürüm #1; denetim kaydında “Ayarlar değişti: zaman aşımı: 60 sn → 90 sn”. İlk sürümde sayı kutuları sitenin stilini almıyordu (bkz. 9. madde, 33. hata) |
| 3 | Deneyler ekranında 3 vakalık (6 cümle) deney başlatıldı | Sayfa kendini yeniledi; 16 saniyede bitti, **%66,7** (4/6): `hizmet_engelleme` ve `tam_engelleme` 2/2, `tek_hizmete_izin` 0/2 (izin ve ret kurallarının sırası yanlış). Rapor `data/deneyler/` altında üç dosya |
| 4 | CSV indirildi | `text/csv`, dosya adı `ceviri-deneyi-1-qwen2.5_7b-instruct.csv`, UTF-8 BOM, noktalı virgüllü başlık ve 6 satır |
| 5 | 20 vakalık deney başlatılıp 3 saniye sonra iki kez durdurma istendi | “Durduruldu”, 3/40 cümle işlenmiş, rapor yazılmış; denetim kaydında tek “Deney durduruldu” |
| 6 | Uygulama aynı veritabanıyla yeniden başlatıldı | Günlükte “Model ayarları veritabanından okundu: sürüm #1”; raporlar klasörde duruyor |

### 7.7 Ağ doğrulaması ve geri alma, gerçek ağda (21.12.2026)

Sanal makinede Ryu `rest_firewall` ve `agent/intentacl_topo.py` (tek OVS anahtarı; guest1, guest2, web,
acct, mgmt) çalışırken; arka uç `intentacl.verification.agent-url=http://127.0.0.1:8000` ile, ajan VM'den
host'un 127.0.0.1 adresine bağlı port yönlendirmesiyle. Elle yürütülmüş kabul denemesidir; toplama
katılmamıştır.

| # | Adım | Gözlenen |
|---|---|---|
| 1 | Ajanın `/health` ve `/hosts` uçları | `ok`; 5 host ve adresleri |
| 2 | Niyet: "guest_net, web_server sunucusuna yalnızca https ile erişebilsin, geri kalan bütün erişimi engellensin." | Çeviri: [1110] izin guest_net → web_server tcp/https, [1000] ret guest_net → web_server any. Çakışma: yalnızca bilgi (genelleme, bilinçli istisna) |
| 3 | Onay | İki kural Ryu'ya yazıldı (kural 2 ve 3); doğrulama kendiliğinden çalıştı: guest1 → 10.0.1.10 **TCP 443 bağlantısı kuruldu (beklenen: erişim var) — Uyumlu**; guest1 → 10.0.1.10 **ping yanıtsız (beklenen: erişim yok) — Uyumlu** |
| 4 | Ret kuralı Ryu'dan doğrudan silindi (denetleyicinin kuralı kaybetmesi), "Yeniden doğrula" | **Uyumsuz:** "Eklenen kural ağda yok"; izin kuralı yine Uyumlu. Küme uyarılı görünür |
| 5 | "Kümeyi geri al" | Yeni küme #2 (`revertOf` = 1): yalnızca izin kuralının silinmesi; ağda artık olmayan ret kuralı "ağda artık yok" diye atlandı |
| 6 | Geri alma kümesinin onayı | İzin kuralı silindi, ağda yalnızca varsayılan izin kaldı. Doğrulama: TCP 443 erişimi var (varsayılan izin) — Uyumlu |
| 7 | Denetim kaydı | Niyet, onay, üç doğrulama (sayılarıyla), geri alma isteği ve onayı sırasıyla kayıtlı |

Bu deneme 10. bölümdeki "YB-13/14 canlı yürütme" eksiğini kapatır. Görülen tek aksaklık ortamdandı:
Mininet'i temizleyen `sudo mn -c` komutu çalışan Ryu'yu da kapatır; Ryu yeniden başlatıldı.

### 7.8 Çok anahtarlı ağ: 9 anahtar, 30 host (21.12.2026)

Önceki bütün ağ denemeleri tek OVS anahtarlıydı. Bir şirket kampüsüne benzeyen daha büyük bir ağda ne
değiştiğini görmek için `agent/intentacl_topo_buyuk.py` yazıldı: üç katmanlı ağaç (çekirdek s1; dağıtım
s2, s3; erişim s4–s9), 30 host. Hostların adresleri ve bağlandıkları anahtarlar
`agent/buyuk_topoloji_verisi.py`'dedir. Arka uç, şirket ölçeğindeki envanterle (`datasets/buyuk-envanter/`,
58 nesne), `switch-id=all`, doğrulama ajanı ve görevler ayrılığı kapalı olarak çalıştı. Model
`qwen2.5:7b-instruct`, istem v10. Bu deneme elle yürütülmüş bir kabul denemesidir; toplama katılmamıştır.

| # | Adım | Gözlenen |
|---|---|---|
| 1 | Ajanın `/hosts` ucu; Ryu modül durumu | 30 host; 9 anahtarın 9'u `disable` (rest_firewall yeni anahtarı kapalı başlatır) |
| 2 | `RyuIntegrationTest` (4 sınama) | İlk koşuda 2 sınama düştü, çünkü sınamalar tek anahtar varsayıyordu: iki kural için 2 yerine 18, on kural için 10 yerine 90 denetleyici kuralı döndü. Sınamalar anahtar sayısını ağdan okuyacak biçimde düzeltildi; 4/4 geçti. Hazırlık 9 anahtarın hepsinde modülü açıp varsayılan izin kuralını yazdı |
| 3 | NFR-PER-03, 9 anahtarda | 10 kural (90 kopya) **200, 175, 170 ms** (tek anahtarda 131–155 ms). Ekleme tek çağrıdır (`POST /firewall/rules/all`); silme anahtar başına ayrı çağrıdır |
| 4 | Niyet: "Misafir ağı web sunucusuna HTTPS ile erişemesin", onay | Kural 9 anahtarın hepsine yazıldı (9 satır). Kendiliğinden doğrulama: guest1 (s5) → web 10.0.1.10 (s7) TCP 443 erişimi yok — **Uyumlu** |
| 5 | Kuralın yalnızca s5'teki kopyası Ryu'dan doğrudan silindi, "Yeniden doğrula" | **Atlandı:** "Anahtarlardaki kurallar bu trafik için farklı sonuç veriyor; paketin hangi anahtardan geçeceği bilinmeden beklenti hesaplanamaz." Ajan erişim görmedi (paket yoldaki s2'de engellendi). Doğrulayıcı tutarsızlığı yakaladı ama hükmü vermedi; aşağıdaki sınırlamaya bakınız |
| 6 | Kalan 8 kopya da silindi, yeniden doğrulama | **Uyumsuz:** "Eklenen kural ağda yok" |
| 7 | Bu kümeyi geri alma isteği | 409: "geri alınacak bir şey kalmadı: ağda artık yok". Doğru davranış |
| 8 | İki kurallı niyet (lab_net → db_server SSH ve MySQL), onay | 18 kopya yazıldı; iki doğrulama da Uyumlu (lab1 s5'te, db s6'da). Onay yanıtı 4,5 sn; bunun çoğu engellenen trafiğin ajanda zaman aşımını beklemesidir |
| 9 | Geri alma ve onayı | Geri alma kümesinde iki silme, her biri 9 kopya; **18 silme 692 ms'de**. Doğrulama: iki erişim de geri geldi — Uyumlu |
| 10 | Ağ ekranından **Kaldır** (LLM'siz): s3'teki kopyanın kimliği ve gerekçe | Küme: "Ağdaki kuralı kaldır: guest_net → file_server any/any". LLM çağrısı yok (deneme 0, token 0); **9 kopyanın hepsi** silme listesinde. Onay ve doğrulama Uyumlu. Denetim kaydında `KALDIRMA_ISTENDI` |
| 11 | LLM ile silme, istem v10: "Personel ağının muhasebe sunucusuna uzak masaüstüyle bağlanmasını engelleyen kuralı kaldırın" | Model kuralı tarif etti; doğrulayıcı aktif kuralla eşleştirdi; tek denemede çevrildi; onayla 9 kopya silindi |
| 12 | Niyet: "Misafir ağından web sunucusuna HTTP ve SSH engellensin" | İki kez **çevrilemedi**: Ollama "token repeat limit reached" hatası döndürdü (model aynı parçayı yineleyip durdu). Aynı istek "...HTTP ve SSH ile erişemesin" biçiminde yazılınca çevrildi |
| 13 | O çeviri | Fazladan bir HTTPS kuralı vardı. Uzman "düzeltme iste" ile gerekçeyi yazdı ("HTTPS kuralı olmasın"); yeni çeviri doğru iki kuralı verdi ve onaylandı |
| 14 | "Misafir ağından web sunucusuna giden engeli kaldırın" (ağda o çift için iki kural) | Model iki kuralı da silmeyi önerdi; tekil "engeli" iki kural diye okundu. Küme reddedildi. Tartışmalı bir okumadır; sistematik ölçümü üçüncü sınama kümesindedir |
| 15 | Arayüz: Ağ ekranında **Kaldır** düğmesi (tarayıcıda) | Gerekçe boşken "Gerekçe yazın." uyarısı; gerekçeyle "Talep oluştur" kümeyi açtı ve kümenin sayfasına geçti. Bu kümede "Düzeltme iste" önerilmez (çevrilecek niyeti yok; bu denemede fark edilip kapatıldı) |
| 16 | Son durum | Ryu'da yalnızca 9 anahtarın varsayılan izin kuralı; ağ ekranında 0 kural |

**Büyük ağda görülen sınırlamalar.**

1. **Ağ ekranı anahtar başına satır gösteriyor.** Bir kural 9 satır, başlıkta "9 kural" olarak görünür.
   Yüzlerce anahtarlı bir ağda bu ekran kullanılamaz; satırlar içerik anahtarına göre (`NetworkSnapshot`
   zaten gruplar) tek satırda toplanıp "9/9 anahtarda" gibi gösterilmelidir. Yapılmadı.
2. **Doğrulama yol bilmiyor.** Kopyalar anahtarlar arasında farklıysa doğrulayıcı hüküm vermiyor (adım 5).
   Topolojinin yol bilgisi (`buyuk_topoloji_verisi.path`) arka uca verilirse yalnızca paketin geçtiği
   anahtarlar değerlendirilebilir. Bugünkü davranış tutucudur: yanlış "Uyumlu" demiyor.
3. **Her kural her anahtara yazılıyor.** `switch-id=all` ile kural sayısı anahtar sayısıyla çarpılır
   (100 kural × 9 anahtar = 900 akış). Kuralın yalnızca kaynağın erişim anahtarına yazılması daha
   ölçeklidir ama topoloji bilgisi gerektirir.
4. **Uygulama süresi anahtar sayısıyla az artıyor** (adım 3, 9): ekleme tek çağrı; silme anahtar başına
   çağrı olduğu için 9 anahtarda 18 silme 0,7 sn sürdü. Yüz anahtarda silmenin birkaç saniyeye çıkması
   beklenir; ölçülmedi.

7.2 ile 7.3 karşılaştırmalıdır: aynı komutlar, tek değişken kuralın ağda olup olmaması. 7.4'te
altı hatalı senaryonun hiçbirinde denetleyiciye kural yazılmamıştır.

## 8. Sanal makine gerektiren ölçümler

5. ve 6. maddedeki ölçümler sanal makinede Ryu ve Mininet çalışırken yapılmıştır. Ortam ayrıntıları
(sürümler, kurulum adımları, port yönlendirmesi) `docs/ryu-deneme-notlari.md` 2. bölümdedir.
Bu ölçümler dışındaki her şey sanal makine olmadan yeniden üretilebilir.

## 9. Test sırasında bulunan ve düzeltilen hatalar

| # | Hata | Nerede | Durum |
|---|---|---|---|
| 1 | Çok anahtarlı ağda bir anahtarda hata çıkınca öncekilere yazılmış kural ağda kalıyordu | YB-12 | Düzeltildi: başarılı olanlar geri alınıyor |
| 2 | Hazırlık ikinci çağrıda hata veriyordu (modül zaten açıkken) | YB-12 | Düzeltildi: yinelenebilir |
| 3 | Denetleyiciye bağlı anahtar yokken işlem sessizce başarılı sayılıyordu | YB-12 | Düzeltildi: açık hata iletisi |
| 4 | Gereksizlik denetiminde öncelik sınırları dışlayıcı alınmıştı | YB-09 | Düzeltildi |
| 5 | Aday–aday çiftlerinde rol sırası tutarsızdı | YB-09 | Düzeltildi |
| 6 | `application.properties` dosyasındaki `intentacl.ryu.*` ayarları **sessizce yok sayılıyordu** | YB-18 | Düzeltildi: ayarlar tek tek okunuyor, gerileme sınaması eklendi |
| 7 | Arka uç ve Ryu aynı portu (8080) kullanıyordu; ikisi aynı makinede birlikte açılamazdı | YB-18 | Düzeltildi: arka uç 8081'de |
| 8 | Geri almada bir adım başarısız olunca devam etmek, yeni izni silip eski izni geri koyamadan korunan trafiği kesebiliyordu | YB-04 | Düzeltildi: ilk başarısız adımda durulur, ağ yeniden okunup önceki durumla karşılaştırılır |
| 9 | Silinen kural geri alınırken bütün anahtarlara ekleniyordu (yalnızca birinde duruyor olsa bile) | YB-04, YB-12 | Düzeltildi: her kopya kendi anahtarına geri konur |
| 10 | Ağda aynısı duran bir kuralı yeniden eklemek, geri almada eski kuralı da siliyordu | YB-04 | Düzeltildi: aynı içerik ve öncelikli kural eklenmez |
| 11 | Korunan akış ihlalinin ciddiyeti yapılandırmada düşürülünce ihlal ağa uygulanabiliyordu | YB-04 | Düzeltildi: korunan akış ihlali her zaman engeller |
| 12 | H2 onaylanan yazmaları diske 500 ms'ye kadar geç işliyordu; süreç bu arada öldürülürse "uygulanıyor" kaydı kayboluyordu | YB-17 | Önce `WRITE_DELAY=0` ile düzeltildi; 16. hata üzerine H2 bırakıldı |
| 13 | Süreç zorla kapatılınca küme numaraları #2'den #33'e sıçradı (H2 kimlik sayacını öbek öbek ayırıyor) | YB-17 | H2 bırakıldı; SQLite `AUTOINCREMENT` boşluk bırakmıyor |
| 14 | Açılıştaki kesinti denetimi bütün kümeleri okuyordu; okunamayan eski bir kayıt uygulamanın açılmasını engelleyebilirdi | YB-17 | Düzeltildi: yalnızca `APPLYING` durumundakiler sorgulanır |
| 15 | Durum geçmişindeki zamanlar mikrosaniyeye yuvarlanıyor, kümenin kendi zamanıyla tutmuyordu | YB-17 | Düzeltildi: zaman nanosaniyeli ISO-8601 metin |
| 16 | H2 dosyası, süreç birkaç kez öldürülüp yeniden açılınca onaylanmış kayıtları kaybetti; yabancı anahtar denetimi tabloda görünen satırı bulamıyordu | YB-17 | Düzeltildi: SQLite'a geçildi (SRS 2.4 de geliştirme için SQLite öngörür; WAL, `synchronous=FULL`); ayrı JVM ile çökme sınaması eklendi |
| 17 | Arayüz dosyaları jar içinde 1980 tarihli göründüğü için tarayıcı onları yıllarca taze sayıyor, güncellemeden sonra eski arayüzü gösteriyordu | YB-01 | Düzeltildi: `Cache-Control: no-cache`, sınaması eklendi; 22. hata ile tamamlandı |
| 18 | Arayüzde onaydan sonra geçmiş okunamazsa küme hâlâ “onay bekliyor” görünüyordu; başka ekrana gidip dönünce aynı küme yeniden onaylanabilir görünüyordu; onay uyarısı kodun yaptığından fazlasını vaat ediyordu | YB-01 | Düzeltildi: sonuç sunucudan yeniden okunur, süren kararlar ekranlar arasında izlenir, metin düzeltildi |
| 19 | Yedek alınırken süreç kapanırsa yarım dosya geçerli yedek adıyla kalabiliyordu; `INSERT OR REPLACE` denetim izi satırını silme tetikleyicisine yakalanmadan değiştirebiliyordu; NUL karakterli ad uzunluk denetimini geçip veritabanı kısıtına takılıyordu | YB-17 | Düzeltildi: geçici dosyaya yazıp ad verme, `recursive_triggers=true` (açılışta denetlenir), NUL reddi; sınamaları eklendi |
| 20 | Oturum açınca CSRF belirteci yenileniyor ama yenisi yanıta yazılmıyordu (yalnızca eskisi siliniyordu); tarayıcı oturumla hiçbir yazma isteği yapamıyordu | YB-03 | Düzeltildi: yeni belirteç oturum açma yanıtında yazılır; sınama yenilenen belirteci denetler |
| 21 | Rol listesinde boş öğe (`null`) olunca doğrulama 400 yerine 500 veriyordu (`Set.of(...).contains(null)` hata fırlatır) | YB-03 | Düzeltildi; sınaması eklendi |
| 22 | `no-cache` yetmedi: dosyaların tarihi hep 1980 olduğu için “değişti mi?” sorusuna sunucu her zaman “değişmedi” (304) diyordu ve yeni sürümden sonra eski arayüz kalıyordu | YB-01 | Düzeltildi: tarih doğrulaması kapatıldı (`use-last-modified=false`); sınaması eklendi |
| 23 | “Düzeltme iste”de yeni küme ile eskisinin kapanması ayrı yazılıyordu: arada süreç kapanırsa ikisi de onay bekler kalırdı. Ayrıca model çevirirken küme başka bir kararla değişirse (ör. `BLOCKED`) düzeltme bunu ezebiliyordu | YB-04, YB-17 | Düzeltildi: ikisi tek işlemde yazılır; küme çeviri sırasında değiştiyse düzeltme 409 ile reddedilir; sınamaları eklendi |
| 24 | Arayüzde çıkış başarısız olsa da “Oturum kapatıldı” yazıyordu; yönetici kendi rollerini değiştirince düğmeler sayfa yenilenene kadar eski rollere göre kalıyordu | YB-01 | Düzeltildi: oturumun kapandığı sunucuya sorulur; kendi rolü değişince oturum bilgisi yeniden okunur |
| 25 | Model aynı yanıtta istenen kuralın yanına onu aynı eylemle kapsayan fazladan bir kural yazınca (düzeltme isteğinde gerekçeye aykırı olarak) bu yalnızca uyarı veriyordu; onaylanınca istenenden fazla trafik kesiliyordu | YB-08, YB-04 | Düzeltildi: aynı yanıttaki gereksiz kural doğrulama hatasıdır, model yeniden dener (arada ters eylemli bir kural varsa ya da kural aynı yanıtta siliniyorsa sayılmaz); düzeltme isteminde gerekçenin önceliği açıkça yazıldı; sınamaları eklendi |
| 26 | Denetim kaydı ilk sürümde niyet metnini, onay notunu ve ret/düzeltme gerekçesini kayda kopyalıyordu; bunlarda gizli bilgi olabilir. Kayıt yazılamadığında günlüğe düşen satır satır sonu içerebiliyor, sahte günlük satırı üretilebiliyordu | YB-15 | Düzeltildi: serbest metin kayda yazılmaz (metin kümenin kendi kaydında), günlük satırı temizlenir |
| 27 | `curl -u` ile yanlış parola denemeleri ve devre dışı bırakılan kullanıcının oturumunun sunucu tarafından kapatılması denetim kaydına geçmiyordu | YB-15, YB-03 | Düzeltildi; sınamaları eklendi (parola kayda girmez) |
| 28 | Rol değişikliğinin “önceki roller” kısmı kilit dışında okunuyordu; aynı anda iki yönetici değiştirirse kayıt yanlış olabilirdi. Onay ağa uygulanıp sonucu kaydedilemezse onay kayda geçmiyordu | YB-15, YB-03 | Düzeltildi: önceki ve sonraki hâl aynı kilit altında okunur; beklenmeyen hatada onay “sonuç bilinmiyor” olarak kayda geçer |
| 29 | Etki özetinde portu belli ama adı `any` olan hizmet “ANY (udp/53)” görünüyordu | Etki özeti | Düzeltildi; ilk sınama koşusu yakaladı |
| 30 | Envanterde bir adresi değiştirmek, ağda zaten duran bir ret kuralının korunan bir akışı kesmesine yol açabiliyordu; envanter değişikliği ve onay ayrı kilitlerdeydi (onay sürerken korunan akış değişebilirdi); aynı veritabanını kullanan iki uygulama birbirinin envanter sürümünün üzerine yazabiliyordu; açıklama alanının sınırı yalnızca arayüzdeydi (modele giden bağlama çok satırlı metin girebiliyordu) | YB-05 | Düzeltildi: kaydetmeden önce ağ okunup korunan akışlar ret kurallarıyla denetlenir, değişiklik onaylarla aynı kilit altında yapılır, sürüm denetimi ve ekleme tek SQL cümlesidir, sunucu tek satır ve 200 karakter sınırı koyar; sınamaları eklendi |
| 31 | Korunan akışın kullandığı ad silinince hata iletisi sunucudaki dosya yolunu ve “Geçersiz IPv4 adresi” yazıyordu | YB-05 | Düzeltildi: ileti akışın adını ve eksik adı söyler, dosya yolu dışarı verilmez |
| 32 | Model ayarları ve deneyler ilk sürümde: ayar kaydı başka bir sağlayıcı için yapılmış olsa da uygulanıyordu (Ollama modeli OpenAI'a gidebilirdi); aynı veritabanını kullanan başka bir uygulama yeni sürüm kaydedince bu uygulama eski ayarla kalıp her kayıtta 409 veriyordu; denetim özeti kilit dışında hesaplanıyordu; deney raporu yazılamazsa yalnızca günlüğe düşüyordu; kapanışta çalışan deneyin sonuçları kaybolabiliyordu; deney bitti görünürken sonuçlar eksik okunabiliyordu; durdurma isteği her seferinde yeniden kayda geçiyordu; küçük örneklem (ör. 60 vaka) silme ve belirsiz niyet kalıplarını hiç almıyordu; test kümesi hatası dosya yolunu gösteriyordu; adreslerdeki parola gösterilebilirdi; deney sayfasından başka sayfaya geçince eski yenileme zamanlayıcısı yeni sayfayı yenileyebiliyordu; 0,25 gibi bir sıcaklık formu kilitliyordu | UI-10, YB-16, YB-01 | Düzeltildi; her biri için sınama eklendi (arayüzdekiler tarayıcıda denendi) |
| 33 | Ayarlar ve deney ekranındaki sayı kutuları sitenin stilini almıyor, dar ve kırık görünüyordu | YB-01 | Düzeltildi: `input[type=number]` diğer kutularla aynı stilde |
| 34 | Bağdaştırıcı çağrıyı, yanıtın içini kendisi denetlemeden önce kaydediyordu: HTTP 200 dönen ama içinde `switch_id` ya da `rule_id` olmayan yanıt kayda “başarılı” geçiyor, okuma olduğu için hiç saklanmıyor ya da işlem hata verdiği hâlde başarılı görünüyordu. Ryu'nun ham hata iletisi kısaltılmadan açıklamaya yazılıyordu | YB-12 (FR-40/41) | Düzeltildi: çağrı denetimden sonra gerçek sonucuyla bir kez kaydedilir, açıklama en çok 500 karakter; sınaması eklendi |
| 35 | Kuralların kaynağı hesaplanırken ağda zaten bulunduğu için **eklenmeyen** kural da kümenin sayılıyordu; geri alma IntentACL dışından konmuş kuralı silebilirdi | YB-04 | Düzeltildi: kaynak, kuralı gerçekten kuran kümedir; geri alma sınaması yakaladı |
| 36 | Erişim beklentisi, çakışma denetimi için varsayılan politikayı ayıklayan ağ görüntüsünden hesaplanıyordu: dönüş yönünde hiçbir kural eşleşmiyor, her TCP denemesi "erişim yok" bekleniyordu | YB-13 | Düzeltildi: beklenti varsayılan politika dahil bütün kurallardan hesaplanır; ilk sınama koşusu yakaladı |
| 37 | Geri alma ilk sürümde: onay anında sahiplik yeniden denetlenmiyordu (arada başka küme aynı kuralı yeniden kurduysa onun kuralı silinirdi); Ryu yeniden başlayıp kuralları kaybettikten sonra yeniden kuran küme sahip sayılmıyordu; port aralığı ağda port başına durduğu için hiç geri alınamıyordu; yalnızca bazı anahtarlarda duran silinmiş kural her anahtara geri eklenirdi | YB-04, YB-13 | Düzeltildi: onayda sahiplik ve anahtar kümesi yeniden denetlenir, son kuran küme sahiptir, aralık port başına işlenir, kısmi kural elle geri eklenmek üzere atlanır |
| 38 | Doğrulama ilk sürümde: denetleyici "eklendi" deyip kuralı kaybettiyse trafik varsayılan izne düşer ve sonuç yanlışlıkla uyumlu çıkabilirdi; doğrulama onayla yarışıyordu; tek hosta giden kuralda kaynak açgözlü seçilip deneme atlanıyordu; dönüş yönündeki porta özel kurallar hesaba katılmıyordu; ajanın bozuk adresi 500 hatası veriyordu; yanıt vermeyen ajan onayı dakikalarca bekletebilirdi; ajan yanıtının boyutu sınırsızdı; adresteki parola günlüğe yazılabilirdi | YB-13 | Düzeltildi: önce kuralın ağda olup olmadığı aranır, doğrulama onay kilidinde yürür, kaynak ve hedef birlikte seçilir, dönüş geçici port aralığında değerlendirilir, toplam süre sınırlı, yanıt 64 KiB ve metinler 300 karakterle sınırlı, adreste kullanıcı bilgisi reddedilir |
| 39 | Ajan ilk sürümde: ping çalışamayınca (çıkış kodu 2) ve soket hatasında "erişim yok" diyordu, bu bir ret kuralını yanlışlıkla doğrulardı; herhangi bir adrese deneme yapıyordu; eş zamanlı UDP denemeleri aynı portu kapmaya çalışıyordu | YB-14 | Düzeltildi: yürütme hatası "Hata" olarak döner, hedef yalnızca topoloji hostları, denemeler sırayla |
| 40 | İkinci inceleme turunda: var olan tek port kuralının üstüne gelen aralık o portu da kendi kuralı sayıp geri almada siliyordu; geri alma kümesine düzeltme istenince geri alma bağı kayboluyordu; onay beklerken bağlanan yeni anahtara kural geri eklenebilirdi; gövdesi bitmeyen ajan yanıtı JDK 26 öncesinde kilidi süresiz tutabilirdi; aynı kümedeki örtüşen aralıklar ortak portu iki kez silmeye çalışıyordu; gidiş kesin engelliyken dönüşün belirsizliği sonucu "belirsiz" yapıp uyumsuzluğu gizliyordu | YB-04, YB-13 | Düzeltildi; her biri için sınama eklendi |
| 41 | Deney durdurma sınaması yükte ara sıra başarısız oluyordu: durdurma isteği ilk cümle başlamadan gelebiliyordu | YB-16 (sınama) | Düzeltildi: sınama ilk cümlenin başlamasını bekler |

1–3 bağdaştırıcı yazılırken ve gerçek Ryu'ya karşı ilk koşuda bulundu; 4–5 çakışma denetleyicisinin
veri kümesi genişletilirken bulundu; 7–11 iş akışı yöneticisinin bağımsız kod incelemesinde (17.12.2026)
bulundu; 12, 13 ve 16 kalıcılık birimi gerçek ortamda zorla kapatılarak denenirken, 14, 15, 18
ve 19 bağımsız kod incelemesinde, 17 arayüz tarayıcıda denenirken bulundu; 20–22 roller eklenirken
sınamalarda ve tarayıcıda, 23–24 bağımsız kod incelemesinde, 25 ekibin elle yaptığı denemede, 26–28, 30, 32 ve 34
bağımsız kod incelemesinde, 29 sınamada, 31 ve 33 tarayıcıda bulundu; 35, 36 ve 41 sınamada, 37–40 iki
turlu bağımsız kod incelemesinde (21.12.2026) bulundu. Hepsinin ardından ilgili test vakaları eklendi.

**6. hata üzerine not.** LLM katmanının ayarları yazılırken aynı bağlama deseni kullanıldı ve
çalışmadığı görüldü. Sebep: `Bindable.ofInstance(record)` ile bağlama yapıldığında Spring,
değiştirilemez bir record'un final alanlarına yazamadığı için **hiçbir ayarı uygulamıyor**,
`orElse` de varsayılanı geri veriyordu. Bağdaştırıcıda yazılı değer varsayılanla aynı olduğu için
(`http://localhost:8080`) hata gözden kaçmıştı; farklı bir Ryu adresi yazan biri sessizce yine
localhost'a bağlanırdı. `RyuAdapterConfigTest` bu davranışı artık gerileme sınaması olarak
denetlemektedir. Hata, kodda bulunmuş olup SRS/SDD değişikliği gerektirmez.

## 10. Kapsam dışı — test yürütmesi yapılamayan gereksinimler

Bunlar STD'de **açıkça** kapsam dışı bildirilmelidir; gizlenmesi belgenin güvenilirliğini düşürür.

| Konu | Sebep |
|---|---|
| YB-16 (model karşılaştırma) | 20.12.2026: iki modelle (`qwen2.5:7b-instruct`, `llama3.1:8b`) ve iki istem sürümüyle (v4, v6) yürütüldü, 5. bölüm. Kalan sınırlama: ikisi de 7–8B sınıfında; daha büyük ya da bulut modeliyle karşılaştırma yapılmadı (8 GB VRAM). Sınama kümesiyle yansız ölçüm 21.12.2026'da yapıldı (5. bölüm) |
| FR-13 (maliyet kaydı) | Alan ve hesap vardır; yerel modelde birim fiyat 0 olduğu için gerçek bir maliyet sayısı ölçülmedi |
| SW-02 (ikinci denetleyici bağdaştırıcısı) | Arayüz (SW-01) tanımlı ve Ryu ile gerçekleştirildi; ONOS gerçekleştirmesi yapılmadı |
| YB-10, 11 | Gerçekleştirilmedi; test tasarımı yapılabilir, yürütme yapılamaz. (17.12.2026: YB-02, YB-04 ve YB-17; 18.12.2026: YB-03; 20.12.2026: YB-15 ve YB-16; 21.12.2026: YB-13 ve YB-14 gerçekleştirildi. YB-10'un onay/ret ve YB-11'in uygulama sırası şimdilik YB-04 içinde) |
| YB-01 otomatik tarayıcı sınaması | Bütün ekranlar (UI-10 ve UI-11 dahil) gerçekleştirildi. Arayüzün otomatik tarayıcı sınaması yok; elle denendi (7.5, 7.6) |

**14.12.2026 değişikliği:** YB-06 ve YB-07 bu listeden çıkmıştır; ikisi de gerçekleştirilmiş ve
birim testleriyle kapsanmıştır. Kapsam dışı kalan, bu birimlerin **gerçek bir modele karşı
yürütülmesidir**, gerçekleştirilmeleri değil.

**21.12.2026 değişikliği:** Yansız doğruluk tahmini (sınama kümesi, 5. bölüm) ve NFR-PER başarım
ölçümleri (11. bölüm) bu listeden çıkmıştır. Aşağıdaki satır ise kapsam dışı değil, bilerek farklı
yapılmış bir gereksinimdir:

| Konu | Açıklama |
|---|---|
| DB-02 (onay ve uygulama tek veritabanı işleminde) | Bilerek farklı gerçekleştirildi: ağa yazma veritabanı işlemine alınamaz. Yerine her kayıt tek işlemde yazılır, ağa yazmadan önce `APPLYING` kaydedilir, yarıda kalan küme açılışta yakalanır (README, Kalıcılık bölümü). DB-01, 03, 04, 05 ve 06 karşılandı ve sınandı |

## 11. Başarım ölçümleri (NFR-PER, 21.12.2026)

SRS 2.3.6'daki altı hedefin altısı da ölçüldü; hepsi eşiğin altında kaldı. Ölçüm makinesi: geliştirme
dizüstü bilgisayarı (16 GB bellek, NVIDIA RTX 3070 Laptop 8 GB); Ryu ve Mininet aynı makinedeki
VirtualBox sanal makinesinde. Süreler ısınmadan sonra alınmıştır; tek tek ölçümler değil, en kötü
değer eşikle karşılaştırılmıştır.

| Gereksinim | Hedef | Ölçülen | Nasıl |
|---|---|---|---|
| NFR-PER-01 çakışma denetimi | 500 aktif kurala karşı 10 aday < 1 sn | **ortanca 13 ms, en kötü 22 ms** (365 çakışma bulundu) | `ConflictPerformanceTest` (otomatik, her derlemede) |
| NFR-PER-02 şema ve anlam doğrulaması | bir küme < 200 ms | **ortanca 9 ms, en kötü 15 ms** (10 kural, biri silme; 500 aktif kural taranır) | `ValidationPerformanceTest` (otomatik, her derlemede) |
| NFR-PER-03 denetleyiciye uygulama | ≤ 10 kurallık küme < 5 sn | **131, 153, 155 ms** (3 koşu; ağı oku, 10 kuralı yaz, ağı yeniden oku); 9 anahtarlı ağda **200, 175, 170 ms** (90 kopya, 7.8) | `RyuIntegrationTest` 4. sınama, gerçek Ryu'ya karşı |
| NFR-PER-04 çeviri (yeniden denemeler hariç) | yerel 7–9B model ortalaması < 30 sn | **ilk deneme ortalaması: qwen 3,5 sn, llama 4,8 sn** (sınama kümesi); 5,0 ve 4,2 sn (geliştirme kümesi) | Deney raporlarındaki deneme süreleri (istem v8) |
| NFR-PER-05 sayfa yükleme (LLM'siz) | < 2 sn | **tarayıcıda giriş sayfası 83 ms**; ekran başına istekler sırayla: ortanca 8 ms, en kötü 32 ms | Tarayıcının Navigation Timing değeri ve `tools/sayfa-yuku-olcumu.py` |
| NFR-PER-06 eşzamanlı kullanıcı | ≥ 5 kullanıcı, başarım kaybı olmadan | **5 kullanıcı: ortanca 9 ms, p95 36 ms, en kötü 70 ms** (tek kullanıcı: 8, 25, 32 ms) | `tools/sayfa-yuku-olcumu.py`, 5 kullanıcı × 20 tur, 900 ekran yüklemesi |

**Çeviri süresinin ayrıntısı.** Yeniden denemeler de sayılınca cümle başına toplam süre ortalaması
4,3–8,4 sn'dir; ama kuyruk uzundur: en kötü cümle qwen'de 43,8 sn, llama'da 144,4 sn sürdü (model aynı
yanıtı tekrarlayıp zaman aşımına kadar üretmeye devam etti). Hedef yeniden denemeleri dışarıda
bıraktığı için bu sayılar gereksinimi bozmaz, ama kullanıcının bazen yarım dakikadan uzun beklediğini
gösterir. Bu süreler yalnızca bu makinenin ekran kartı için geçerlidir.

**Eşzamanlı kullanıcının ayrıntısı.** 5 kullanıcıda ortanca neredeyse değişmedi (8 → 9 ms), p95
25'ten 36 ms'ye çıktı; en çok etkilenen ekran, Ryu'yu da okuyan "Ağ durumu" oldu (p95 30 → 61 ms).
10 kullanıcıda da en kötü yükleme 72 ms'dir. "Başarım kaybı olmadan" ifadesi, kullanıcının fark
edeceği bir yavaşlama olmaması (bütün yüklemelerin 2 sn eşiğinin çok altında kalması) olarak
yorumlanmıştır.

**Sınırlamalar.** Veritabanı küçüktür (birkaç değişiklik kümesi ve denetim kaydı); binlerce kayıtla
denetim kaydı ekranı yeniden ölçülmelidir. Eşzamanlı ölçümde kullanıcılar yalnızca okuma yaptı; aynı
anda yapılan onaylar sınanmadı (onaylar küme başına sırayla işlenir, README Kalıcılık bölümü).
NFR-PER-03 ve -05/06 elle yürütülür, çünkü sanal makine ve çalışan bir sunucu gerektirir.

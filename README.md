# IntentACL

**Yazılım Tanımlı Ağların Niyet Tabanlı Yaklaşımla Yönetimi** — Gazi Üniversitesi Bilgisayar Mühendisliği, BM495 Bitirme Projesi (2026–2027 Güz)

Doğal dilde ifade edilen erişim niyetlerini ACL kurallarına çeviren, kuralları mevcut kurallarla deterministik olarak çakışma açısından denetleyen, ağ uzmanının onayına sunan ve onaylanan kuralları Ryu SDN denetleyicisi üzerinden ağa uygulayan web tabanlı sistem.

- **Hazırlayanlar:** İsa Emir YÜKSEL, Kutay YAŞAR
- **Danışman:** Doç. Dr. Mehmet DEMİRCİ

## Depo yapısı

| Klasör | İçerik |
|---|---|
| `core/` | Ortak kural modeli (`com.intentacl.rule`) ve deterministik çakışma denetleyicisi (`com.intentacl.conflict`, YB-09). Yalnızca JDK'ye bağımlı; Spring'e bağımlılık eklenirse derleme durur. |
| `backend/` | Spring Boot arka uç (Java 21 hedefli). `core`'u kütüphane olarak kullanır; diğer yazılım birimleri `com.intentacl.*` paketlerinde. |
| `frontend/` | React + TypeScript web istemcisi (YB-01). Henüz oluşturulmadı. |
| `agent/` | Mininet test topolojileri (tek anahtarlı `intentacl_topo.py`; 9 anahtar ve 30 hostlu kampüs `intentacl_topo_buyuk.py`) ve doğrulama ajanı (YB-14). |
| `datasets/` | Çeviri test kümesi (SRS FR-42, FR-47): beklenen çıktılar `datasets/ceviri/beklenen-v1.json`, 200 niyet cümlesi `datasets/ceviri/uretilen/`. Ayrıca çakışma denetleyicisi test vakaları (`datasets/cakisma/`, NFR-REL-02) ve bağdaştırıcı test vakaları (`datasets/bagdastirici/`). |
| `docs/` | SRS, SDD ve deneme notları. |
| `docs/test-kanitlari.md` | Ölçülmüş test kanıtları: birim bazında test sayıları ve kapsam, veri kümesi özetleri, ağ ölçümleri, kapsam dışı bırakılanlar |

## Durum

| Birim | Durum |
|---|---|
| Ortak kural modeli (`core`, `com.intentacl.rule`) | Tamamlandı, testli |
| YB-09 Çakışma Denetleyicisi (`core`, `com.intentacl.conflict`) | Tamamlandı, testli; 233 vakalık test kümesi (`datasets/cakisma/`), bağımsız doğrulayıcı, kapsam ≥ %80 denetimi. Backend'de `ConflictDetectorConfig` ile Spring bileşeni |
| YB-08 Şema ve Anlam Doğrulayıcı (`com.intentacl.validation`) | Tamamlandı, testli; şema: `backend/src/main/resources/schema/ara-temsil-v1.schema.json` (SDD Ek A). Silme isteklerinin (`"islem": "sil"`) ağdaki karşılığını bulur. İstem v10'dan beri model silinecek kuralı listeden kopyalamaz, tarif eder (kaynak ve hedef zorunlu; eylem, protokol ve port biliniyorsa). Eşleşme yoksa ya da birden çok kural uyuyorsa model yeniden denenmez; kullanıcıya adaylar listelenerek sorulur. Aynı yanıtta biri ötekini aynı eylemle kapsayan iki kural (fazladan, gereksiz kural) da hatadır ve model yeniden dener |
| YB-05 Ağ envanteri ve ad çözümleme (`com.intentacl.context`) | Tamamlandı, testli; envanter (`datasets/envanter.json`) ve korunan akışlar (`datasets/korunan-akislar.json`) dosyadan okunur, envanter çeviri istemine verilir. Yönetici envanteri arayüzden düzenler (UI-08); her kayıt veritabanında yeni bir sürümdür, en sonuncusu geçerlidir |
| YB-15 Denetim kaydı (`com.intentacl.audit`) | Tamamlandı, testli; oturum açma/kapama (başarısızlar dahil), kullanıcı ve rol değişiklikleri, parola işlemleri, yedek, envanter ve model ayarı değişikliği, deney başlatma ve durdurma, niyet, onay, ret, düzeltme isteği ve yetkisiz istekler yalnızca eklenebilir `denetim_kaydi` tablosuna yazılır. Parola ve serbest metin (niyet, not, gerekçe) yazılmaz |
| YB-04 Niyet ve iş akışı yöneticisi (`com.intentacl.workflow`) | Tamamlandı, testli; niyet → çeviri → anahtar başına çakışma denetimi → onay kuyruğu → onayda ağ yeniden okunup denetim yinelenir → uygulama (hata hâlinde geri alma ve ağı yeniden okuyarak doğrulama). Ağa yazmadan önce `APPLYING` kaydedilir; uygulama yarıda kapanırsa açılışta fark edilir |
| YB-17 Kalıcılık (`com.intentacl.persistence`) | Tamamlandı, testli; değişiklik kümeleri ve durum geçmişi (denetim izi) SQLite veritabanında (`backend/data/intentacl.db`), şema Flyway göçleriyle, çalışırken tek çağrıyla yedek. Süreç öldürülse de onaylanmış kayıtlar kaybolmaz (ayrı JVM ile çökme testi) |
| YB-02 REST API (`com.intentacl.api`) | Tamamlandı, testli; uç noktalar aşağıda, hatalar RFC 9457 biçiminde. Niyeti giren ve karar veren, oturum açmış kullanıcıdır |
| YB-03 Kimlik doğrulama ve yetkilendirme (`com.intentacl.auth`, `config/SecurityConfig`) | Tamamlandı, testli; oturum + CSRF, bcrypt, üç rol (Talep Eden, Ağ Uzmanı, Yönetici) ve her uç noktada rol denetimi, kullanıcı yönetimi, görevler ayrılığı. Aşağıda “Kullanıcılar ve roller” |
| YB-12 Ryu bağdaştırıcısı (`com.intentacl.adapter`) | Tamamlandı, testli; 34 vakalık test kümesi (`datasets/bagdastirici/`), her REST çağrısı günlüğe, yazma çağrıları ve başarısız çağrılar `uygulama_kaydi` tablosuna kümesiyle birlikte yazılıyor (FR-40, FR-41), kapsam ≥ %80 denetimi. gerçek Ryu'ya karşı entegrasyon testi sanal makinede geçti (10.12.2026) |
| YB-06 LLM sağlayıcı katmanı (`com.intentacl.llm`) | Tamamlandı, testli; Ollama ve OpenAI uyumlu API ortak arayüz arkasında (SDD tasarım kararı), sağlayıcı kod değişmeden ayarla seçilir (FR-08). Yönetici modeli, sıcaklığı, yeniden deneme sayısını ve zaman aşımını Ayarlar ekranından yeniden başlatmadan değiştirir (UI-10); her kayıt `llm_ayari` tablosunda yeni bir sürümdür |
| YB-16 Deney ve değerlendirme (`com.intentacl.experiment`) | Tamamlandı, testli; çeviri test kümesi arayüzden seçilen modelle arka planda çalıştırılır, sonuç beklenen çıktıyla puanlanır, ilerleme izlenir, deney durdurulabilir; rapor Markdown, JSON ve CSV (UI-11, FR-42…47). Aynı kod `TranslationExperimentTest` ile komut satırından da çalışır. İki modelle ölçüldü: istem v8 ile `qwen2.5:7b-instruct` %89,0, `llama3.1:8b` %86,5 (`datasets/ceviri/sonuclar/OKU.md`) |
| YB-07 Çeviri hizmeti (`com.intentacl.translation`) | Tamamlandı, testli; şema hatasında en fazla iki yeniden deneme, belirsiz niyette soru döndürür, her deneme kaydedilir (FR-13) |
| Çeviri test kümesi (`datasets/ceviri/`) | 100 vaka / 200 niyet cümlesi. Deney yerel iki modelle yürütüldü: istem v8 ile `qwen2.5:7b-instruct` **%89,0**, `llama3.1:8b` **%86,5** doğruluk (v6'da %84,0 ve %85,0; v4'te %74,0 ve %70,0; v2'de %68,5), hata payı ±%1,5. İstem bu kümeye bakılarak yazıldığı için yansız sayı ayrı **sınama kümesinden** gelir (`datasets/sinama/`, 40 vaka, 120 İngilizce ve Türkçe cümle): **%80,0** ve **%84,2**. Bu kümenin bulgusuyla yazılan istem v9 (modele verilmemiş bilgiye atıf yapan istek belirsizdir), daha zor olan **ikinci sınama kümesinde** (`datasets/sinama2/`) ölçüldü: **%68,3** ve **%76,7** (aynı kümede v8: %65,0 ve %72,5; fark anlamlı değil). v9'da en zayıf işlem silmeydi (%20–40); istem v10 ile model silinecek kuralı tarif ediyor, eşleştirmeyi doğrulayıcı yapıyor: yalnız silmeden oluşan üçüncü sınama kümesinde (`datasets/sinama3-silme/`) %38,3 → **%71,7** ve %23,3 → **%86,7**. Bunun bedeli "yalnızca X'e izin ver" isteklerindeki düşüştür; ölçümden önce dondurulan **dördüncü sınama kümesinde** (`datasets/sinama4/`) v10 ile **%72,5** ve **%69,2** (v9 istemiyle %70,0 ve %73,3; fark anlamlı değil). v6'dan beri kendi kuralları birbirini gölgeleyen çeviri somut düzeltmeyle, v7'den beri hiçbir trafiği değiştirmeyen izin kuralı da (v8'de eklenecek ret kuralı hazır verilerek) modele geri gönderilir. Sonuçlar ve çözümleme: `datasets/ceviri/sonuclar/` |
| YB-13 Doğrulama istemcisi (`com.intentacl.verification`, `core` içinde erişim modeli) | Tamamlandı, testli; uygulanan her kural için Mininet'te test trafiği istenir (ICMP için ping, TCP/UDP için bağlantı denemesi), gözlenen sonuç ağdaki kurallardan hesaplanan beklentiyle karşılaştırılır ve kümeye eklenir (FR-37, FR-38). Uyumsuzlukta uzman uyarılır ve kümenin tersini yapan bir geri alma kümesi önerilir; geri alma da onaydan geçer (FR-39). Aşağıda “Ağ doğrulaması ve geri alma” |
| YB-14 Mininet doğrulama ajanı (`agent/dogrulama_ajani.py`) | Tamamlandı, birim testli (`python -m unittest test_dogrulama_ajani`, `agent/` içinde) ve gerçek Ryu + Mininet'e karşı uçtan uca denendi (21.12.2026, `docs/test-kanitlari.md` 7.7); topoloji betiğinin içinde çalışan küçük HTTP sunucusu: `GET /hosts`, `POST /probe` (SDD AR-05). Komutlar kabuk kullanmadan, ilgili hostun ağ ad alanında çalışır |
| Ryu + Mininet ortamı | Elle doğrulandı (bkz. `docs/ryu-deneme-notlari.md`) |
| YB-01 Web arayüzü (`backend/src/main/resources/static/`) | Giriş, niyet girişi, değişiklik kümeleri (onay kuyruğu, ayrıntı, onay/ret/düzeltme iste), ağ, envanter düzenleme, kullanıcı, denetim kaydı, ayarlar ve deney ekranları. Arka uç sunar (`http://localhost:8081/`); ayrı derleme yok |
| Diğer birimler (YB-10 ayrı onay hizmeti, ...) | Paketler oluşturuldu, gerçekleştirilmedi. YB-10'un onay/ret/düzeltme işi şimdilik YB-04 içinde |

## Derleme, test ve çalıştırma

Gereken: JDK 21 veya üstü (geliştirmede JDK 26 kullanılıyor; kod Java 21 seviyesinde derleniyor). `JAVA_HOME`
ortam değişkeni JDK klasörünü göstermelidir.

Proje çok modüllüdür (`core`, `backend`); komutlar **proje kökünde** çalıştırılır:

```bash
./mvnw verify                                   # bütün testler + kapsam denetimi. Windows: .\mvnw.cmd verify
./mvnw -pl core test -Dtest=ConflictDatasetTest # yalnızca çakışma test vakaları
./mvnw -pl backend -am test -Dtest=AdapterDatasetTest
                                                # yalnızca bağdaştırıcı test vakaları
./mvnw -pl backend -am test -Dtest=ConflictPlaygroundTest
                                                # çakışmayı elle dene (backend/playground/)
./mvnw -pl backend -am test -Dtest=CeviriPlaygroundTest "-Dintentacl.deney.adres=http://localhost:11434"
                                                # niyet cümlesini elle çevirt (Ollama gerekir)
./mvnw -DskipTests package && cd backend && java -jar target/backend-0.0.1-SNAPSHOT.jar
                                                # arka ucu başlat (http://localhost:8081)
```

> **PowerShell notu:** içinde nokta geçen `-D` argümanlarını tırnak içine alın
> (`"-Dintentacl.ryu.base-url=http://127.0.0.1:8080"`). PowerShell bunları noktadan bölebiliyor ve
> Maven ikinci parçayı yaşam döngüsü aşaması sanıp `Unknown lifecycle phase` hatası veriyor. Tırnak
> cmd.exe ve bash'te de sorunsuz çalışır. Tek test çalıştırmak için ayrıca bir bayrak gerekmez:
> `failIfNoSpecifiedTests=false` iki modülün `pom.xml`'inde ayarlı.

Çıktılar:

- Çakışma test raporu: `core/target/cakisma-raporu/rapor.md` ve `rapor.json`
- Bağdaştırıcı test raporu: `backend/target/bagdastirici-raporu/rapor.md` ve `rapor.json`
- Kod kapsamı (SRS NFR-MNT-05): `core/target/site/jacoco/index.html` ve
  `backend/target/site/jacoco/index.html`. `verify`, core'da `rule` ve `conflict`, backend'de
  `adapter`, `validation`, `llm`, `translation`, `context`, `workflow`, `api`, `persistence` ve `auth` paketlerinde satır
  veya dal kapsamı %80'in altına düşerse başarısız olur.

Çakışma ciddiyetleri `backend/src/main/resources/application.properties` dosyasından değiştirilebilir
(ör. `intentacl.conflict.severity.CORRELATION=BLOCKING`).

## Web arayüzü (YB-01)

Arka uç açıkken tarayıcıda `http://localhost:8081/` adresine gidin ve oturum açın (ilk kullanıcı
için aşağıdaki “Kullanıcılar ve roller” bölümüne bakın). Ekranlar ve düğmeler rolünüze göre görünür.

| Ekran | Ne gösterir | SRS |
|---|---|---|
| Oturum aç | Kullanıcı adı ve parola; üst çubukta kullanıcı, rolleri, parola değiştirme ve çıkış | UI-01 |
| Niyet | Niyet metni, örnek niyetler, envanterdeki adlar; “Çevir” sonrası önerilen kurallar ve çakışmalar. Model soru sorarsa yanıt yazılıp niyet yeniden çevrilir | UI-02, UI-05, UI-12 |
| Değişiklik kümeleri | Durumlara göre süzülen liste: giren, tarih, en yüksek çakışma ciddiyeti. Ayrıntıda **etki özeti** (onaylanırsa ağda ne değişir, sade cümlelerle; niyette geçen bir hizmete hiçbir kural dokunmuyorsa uyarı), kurallar tablosu, ciddiyete göre renkli çakışmalar, “Onayla ve ağa uygula”, gerekçeli “Reddet” ve “Düzeltme iste” (yalnızca Ağ Uzmanı), uygulama kaydı, modelin her denemesi ve ham çıktısı, durum geçmişi, düzeltilen kümeler arasında bağlantı | UI-03, UI-04, UI-06 |
| Ağ | Denetleyiciden o an okunan kurallar (öncelik sırasıyla, süzülebilir, “Yenile” düğmesiyle), özet (kural, anahtar, ret/izin sayısı) ve her kuralın **geldiği niyet**: kuralı ağa koyan değişiklik kümesine bağlantı, niyet metni, giren, onaylayan ve uygulanma zamanı. IntentACL dışından konan kurallar ayrıca belirtilir. Altta envanter ve korunan akışlar | UI-07 (kısmen) |
| Envanteri düzenle (yalnızca Yönetici; Ağ ekranından) | Ad, tür, değer, açıklama satırları; satır ekleme/silme; kaydedince yeni sürüm. Başka bir yönetici araya girdiyse güncel envanteri yükleme önerilir | UI-08 |
| Kullanıcılar (yalnızca Yönetici) | Kullanıcı oluşturma, rol atama, devre dışı bırakma, parola belirleme; veritabanı yedeği | FR-49 |
| Denetim kaydı (yalnızca Yönetici) | Kim, ne zaman, nereden, ne yaptı; olay türüne ve kullanıcıya göre süzme, eskiye doğru sayfalama. Başarısız giriş ve yetkisiz istekler kırmızıyla | UI-09 |
| Ayarlar | Herkes geçerli ayarları görür: LLM sağlayıcısı, adres, model, sıcaklık, yeniden deneme, zaman aşımı, istem sürümü, Ryu adresi, görevler ayrılığı. Yönetici model ayarlarını değiştirir; sağlayıcıdaki modeller listeden seçilebilir | UI-10 |
| Deneyler (yalnızca Yönetici) | Model ve vaka sayısı seçilip deney başlatılır; ilerleme çubuğu, doğruluk, kalıba göre doğruluk, sonuç türleri, yanlış sonuçlar; durdurma ve CSV indirme | UI-11 |

Zamanlar UTC saklanır, arayüzde İstanbul saatiyle gösterilir (SRS DB-03). Sunucudan gelen metinler
(niyet, model çıktısı, açıklamalar) hiçbir yerde HTML olarak yorumlanmaz; ayrıca sunucu
`Content-Security-Policy` ile yalnızca kendi betiğinin çalışmasına izin verir (SRS NFR-SEC-08).

**Düzeltme iste** (SRS FR-30): uzmanın gerekçesi, önceki öneriyle birlikte modele geri bildirim olarak
verilir ve niyet yeniden çevrilir. Yeni bir küme oluşur (niyeti giren aynı kalır); eskisi “Düzeltme
istendi” (`REVISED`) olur ve iki küme birbirine bağlanır. Modele önceki öneriyi temel almaması,
gerekçe isteğin bir kısmıyla çelişiyorsa gerekçeye uyması söylenir. Model yine de istenen kuralın
yanına onu kapsayan fazladan bir kural yazarsa (ör. “yalnızca HTTP engellensin” denmişken HTTP'nin
yanına bütün TCP'yi engelleyen bir kural) doğrulayıcı bunu reddeder ve model yeniden dener; böylece
uzmanın önüne biri gereksiz iki kural gelmez. Model gerekçeyi yine dikkate almazsa uzman reddedebilir
ya da yeniden düzeltme isteyebilir. Ağda **zaten duran** bir kuralla gereksizlik ise yalnızca uyarıdır
(yeni kural bilinçli olarak eskisini genişletiyor olabilir); birebir aynı kural (aynı içerik ve
öncelik) uygulamada ikinci kez eklenmez, uygulama kaydına “zaten ağda” yazılır.

Kuralın geldiği niyet, denetleyici numarasına göre değil içeriğe göre bulunur (Ryu yeniden başlayınca
numaralar sıfırlanır): uygulanmış kümeler uygulanma sırasıyla izlenir, kuralı gerçekten kuran (en son
ekleyen) küme kaynak sayılır; ağda zaten durduğu için kuralı eklemeyen küme kaynak sayılmaz. Bir küme
kuralı silince bağlantı kalkar ve yeniden ekleyen küme yeni kaynak olur.

**Etki özeti.** Uzman kural tablosunu okumadan önce kümenin ne yapacağını görür: “Engellenir: guest_net
(10.0.3.0/24) → web_server (10.0.1.10/32), HTTP (tcp/80)”, “Engel kaldırılır: … Bu trafiğe artık altındaki
kurallar (yoksa varsayılan izin) uygulanır.” Niyette ping, SSH, HTTP, HTTPS, RDP, SMTP, MySQL ya da DNS
geçiyor ama kümedeki hiçbir kural o trafiğe dokunmuyorsa uyarı çıkar (canlı denemede “ping engelini
kaldır” niyetine modelin TCP kuralını seçtiği görülmüştü). Uyarı anahtar sözcüğe dayanır ve sabit
portlarla çalışır; envanterde bir hizmetin portu değiştirilirse uyarı yanılabilir. Özet önerilen
değişiklikleri anlatır: ağda birebir aynısı zaten duran bir kural uygulamada atlanır (uygulama kaydına
bakın).

**Envanter düzenleme** (UI-08). Yönetici, Ağ ekranındaki “Envanteri düzenle” ile adları, türleri ve
değerleri değiştirir. Her kayıt `envanter_surumu` tablosuna yeni bir sürüm olarak eklenir (eskiler
silinmez); açılışta en son sürüm, hiç sürüm yoksa envanter dosyası kullanılır. Yeni envanter hemen
sonraki çevirilere ve çakışma denetimlerine uygulanır; var olan kümeler ve ağdaki kurallar değişmez
(kurallar adreslerle saklanır). Bir değişiklik şu durumlarda reddedilir: geçersiz ad ya da değer,
yinelenen ad, korunan bir akışın kullandığı adın silinmesi ya da hizmete çevrilmesi, ağda zaten duran
bir ret kuralının yeni adreslerle korunan bir akışı kesmesi (bunun için ağ okunur; okunamazsa değişiklik
yapılmaz) ve başka bir yöneticinin araya girmesi (409). Envanter değişikliği onaylarla aynı kilit
altında yapılır: bir onay sürerken korunan akışlar değişmez. Açıklamalar modele verilen bağlama girdiği
için tek satır ve en fazla 200 karakterdir. Korunan akış dosyası sonradan değişir ve kayıtlı envanterle
uyuşmazsa uygulama açılmaz ve sürüm numarasını söyler; dosyayı düzeltin ya da uygulamayı
`--intentacl.protected-flows-file=` (boş) ile açıp envanteri arayüzden düzeltin.

**Denetleyici çağrı kaydı** (FR-41). Ryu'ya yapılan yazma çağrıları (modülü açma, kural ekleme ve
silme, geri alma dahil) ve başarısız her çağrı `uygulama_kaydi` tablosuna yazılır: zaman, anahtar,
yöntem, yol, istek gövdesi, HTTP durumu, yanıt (en çok 4000 karakter), başarılı mı, açıklama, süre ve
çağrının hangi değişiklik kümesinin onayında yapıldığı. Başarılı okumalar (kural listesi) çok sık
olduğu için yalnızca sunucu günlüğüne yazılır. Küme ayrıntı ekranında “Denetleyici çağrıları”
açılınca o kümenin çağrıları görünür. Kayıt yazılamazsa ağdaki işlem yarıda kalmaz, hata günlüğe
yazılır. Tablo yalnızca eklenebilir.

**Ağ doğrulaması ve geri alma** (YB-13, YB-14; FR-37…39). `intentacl.verification.agent-url` ayarlıysa,
onaylanıp ağa uygulanan küme hemen doğrulanır. Kümedeki her değişiklik için ajandan, kuralın kaynak
önekindeki bir hosttan hedef önekindeki bir hosta deneme istenir: protokol `any` ise ping, TCP portu
`any` ise 80, UDP portu `any` ise 53 denenir. Beklenen sonuç, ağdaki **bütün** kurallardan (varsayılan
politika dahil) hesaplanır: en büyük öncelikli eşleşen kural karar verir, eşleşme yoksa paket düşer,
dönüş yönü de geçmelidir (rest_firewall durum tutmaz). Sonuç türleri: Uyumlu, Uyumsuz, Atlandı (topolojide
uygun host yok ya da anahtarlar farklı karar veriyor), Hata (ajan denemeyi yapamadı). Uyumsuz ya da hatalı
bir deneme varsa küme ekranında “Ağ doğrulaması” paneli kırmızı uyarı verir; uzman “Yeniden doğrula” ya da
“Kümeyi geri al” diyebilir. Geri alma, eklenen kuralları silen ve silinen kuralları geri ekleyen **yeni bir
küme** üretir; o küme de çakışma denetiminden ve onaydan geçer. Kümenin koymadığı kurallara (ağda zaten
bulunduğu için eklenmeyen ya da IntentACL dışından konmuş) dokunulmaz. Doğrulama yapılamazsa onay geri
alınmaz; hata denetim kaydına yazılır. Sonuçlar yalnızca eklenebilir `dogrulama_sonucu` tablosundadır.
Deneme yapılmadan önce kuralın kendisi aranır: eklenen kural ağda yoksa ya da silinen kural hâlâ
duruyorsa sonuç doğrudan Uyumsuz olur. Doğrulama onaylarla aynı kilitte yürür (denemeler sürerken ağ
değişmez) ve toplam süresi en çok 60 saniyedir (ya da istek zaman aşımının dört katı); kalan denemeler Hata
olur. Dönüş yönü Linux'un geçici port aralığında (32768–60999) değerlendirilir; bu aralığın yalnızca bir
kısmında farklı karar veren bir kural sonucu belirsiz yapar. Geri alma onaylanırken silinecek kuralların hâlâ
geri alınan kümenin olduğu ve geri eklenecek kuralın anahtar kümesinin değişmediği yeniden denetlenir.
Geri alma kümesi için düzeltme istenemez.

Bilinen sınırlamalar: kural ağda en az bir anahtarda bulunuyorsa var sayılır (tek anahtardaki eksik kopya
yakalanmaz); ajan kimlik doğrulaması yapmaz, yalnızca topolojideki hostlar arasında ve aynı anda tek deneme
yapar, VM'in dışına yalnızca host'un 127.0.0.1 adresine bağlı port yönlendirmesiyle açılır; süren bir deneme
süre dolduğunda kesilmez (istek zaman aşımıyla sınırlıdır).

**Denetim kaydı** (YB-15, UI-09). Güvenlikle ilgili her olay `denetim_kaydi` tablosuna yazılır:
oturum açma (başarısız denemeler ve `curl -u` ile yanlış parola dahil) ve kapama (devre dışı bırakılan
kullanıcının oturumunun sunucu tarafından kapatılması dahil), kullanıcı oluşturma, rol değişikliği
(önceki → sonraki), etkinleştirme/devre dışı bırakma, parola değişikliği ve belirleme, yedek, envanter
ve model ayarı değişikliği, deney başlatma ve durdurma, niyet girişi, onay, ret, düzeltme isteği ve yetkisiz istekler (rol yetmiyor, CSRF belirteci
eksik, görevler ayrılığı). Tablo yalnızca eklenebilir: güncelleme ve silme tetikleyicilerle engellenir.
Parolalar ve serbest metinler (niyet, onay notu, ret ve düzeltme gerekçesi) kayda yazılmaz, çünkü
içlerinde gizli bilgi olabilir; o metinler kümenin kendi kaydında durur ve kayıttaki küme numarasından
ulaşılır. Kayıt yazılamazsa işlem durmaz, hata günlüğe yazılır.

**Model ayarları** (UI-10, FR-08). Yönetici Ayarlar ekranından modeli, sıcaklığı (0–2), şema hatasında
yeniden deneme sayısını (0–5) ve tek çağrının zaman aşımını (1–600 sn) değiştirir; “Sağlayıcıdaki modelleri
getir” Ollama'da kurulu modelleri (OpenAI uyumlu API'de `/v1/models`) listeler. Yeni ayar hemen sonraki
çevirilerde kullanılır, süren bir çeviri eski ayarla biter. Her kayıt `llm_ayari` tablosuna yeni bir
sürüm olarak eklenir ve denetim kaydına “önce → sonra” biçiminde geçer; açılışta son sürüm
`application.properties` dosyasındaki LLM satırlarının yerine geçer. Sağlayıcı ve adres arayüzden
değiştirilemez: OpenAI uyumlu sağlayıcıda API anahtarı o adrese gönderilir, adresi arayüzden değiştirmek
anahtarı başka bir sunucuya yollatabilirdi. Kayıt hangi sağlayıcı için yapıldıysa yalnızca o sağlayıcıda
uygulanır; dosyadaki sağlayıcı sonradan değiştirilirse eski kayıt yok sayılır (Ollama modeli OpenAI'a
gönderilmez). Gösterilen adreslerde kullanıcı adı/parola ve sorgu dizgesi gizlenir.

**Deneyler** (UI-11, YB-16, FR-42…47). Yönetici Deneyler ekranında model ve vaka sayısını seçip çeviri
test kümesini (100 vaka, 200 cümle) çalıştırır. Deney arka planda yürür; sayfa 4 saniyede bir yenilenir
ve doğruluk, kalıba göre doğruluk, sonuç türleri, sağlayıcı hataları, ortanca gecikme, token sayısı ve
yanlış sonuçlar görünür. Vaka sayısı küçültülürse kalıplar sırayla dolaşılarak seçilir, böylece 9 vakada
bile bütün kalıplar (silme, belirsiz niyet...) temsil edilir. Sağlayıcı, adres, sıcaklık ve yeniden
deneme Ayarlar'dan gelir; model deney için ayrıca seçilebilir ve canlı ayarı değiştirmez. Aynı anda tek
deney çalışır. “Durdur” o anki cümle bitince durdurur. Biten (ya da durdurulan) deneyin raporu
`backend/data/deneyler/deney-N-<zaman>-<model>/` klasörüne yazılır: `ceviri-raporu.md`,
`ceviri-sonuclari.json` ve `ceviri-sonuclari.csv` (noktalı virgülle ayrılmış, Excel için UTF-8 BOM; “=”,
“+”, “-”, “@” ile başlayan hücrelerin önüne tek tırnak konur). CSV ekrandan da indirilir. Deney ağa kural
yazmaz ve çeviri kayıtlarına girmez, ama canlı çeviriler aynı model sunucusunu kullandığı için yavaşlar.
Deney listesi bellekte tutulur (son 20); uygulama yeniden başlayınca liste boşalır, raporlar klasörde
kalır. Uygulama kapanırken çalışan deney durdurulur ve raporu yazılır (en çok 15 sn beklenir). Test
kümesi `intentacl.experiment.data-dir` klasöründen okunur; deney, kümenin kendi envanterini
(`datasets/envanter.json`) kullanır, arayüzden düzenlenen envanteri değil, çünkü beklenen çıktılar o
envantere göre yazılmıştır.

## Kullanıcılar ve roller (YB-03)

| Rol | Yapabildikleri |
|---|---|
| Talep Eden (`TALEP_EDEN`) | Niyet girer |
| Ağ Uzmanı (`AG_UZMANI`) | Kümeleri onaylar, reddeder, düzeltme ister (SRS NFR-SEC-02: onayı yalnızca bu rol verir) |
| Yönetici (`YONETICI`) | Kullanıcıları yönetir, envanteri düzenler, denetim kaydını görür, veritabanı yedeği alır |

Oturum açmış herkes kümeleri, geçmişlerini ve ağı görebilir. Bir kullanıcının birden çok rolü olabilir.
**Görevler ayrılığı** varsayılan olarak açıktır (`intentacl.auth.separation-of-duties=true`): kimse
kendi girdiği niyetten oluşan kümeyi onaylayamaz (403); reddedebilir ve düzeltme isteyebilir.

**İlk yönetici.** Veritabanında hiç kullanıcı yoksa açılışta `yonetici` kullanıcısı oluşturulur. Parolası
`INTENTACL_AUTH_INITIAL_ADMIN_PASSWORD` ortam değişkeninden alınır; verilmezse rastgele üretilir ve
günlüğe bir kez yazılır (`İlk yönetici oluşturuldu. Kullanıcı: yonetici  Parola: ...`). Oturum açınca
**Parola** bağlantısından değiştirin, sonra Kullanıcılar ekranından diğer kullanıcıları oluşturun.

Kurallar: parolalar bcrypt ile özetlenir (SRS NFR-SEC-01), en az 8 karakter; kullanıcı adı küçük harf,
3–32 karakter; kullanıcılar silinmez, devre dışı bırakılır; etkin en az bir yönetici kalır. Devre dışı
bırakılan kullanıcının açık oturumu bir sonraki isteğinde kapanır; rol değişiklikleri hemen geçerlidir.
Başarısız oturum açma denemeleri günlüğe ve denetim kaydına yazılır; kullanıcı adının var olup olmadığı söylenmez.

Tarayıcı oturumu çerezle tutulur; her yazma isteği CSRF belirteci taşır (`XSRF-TOKEN` çerezi →
`X-XSRF-TOKEN` başlığı; arayüz bunu kendisi yapar). Betikler ve `curl` HTTP Basic kullanabilir:
`curl -u ad:parola ...`. `Authorization` başlığı taşıyan isteklerde CSRF denetimi yapılmaz; bu güvenlidir,
çünkü sunucu tarayıcıya hiçbir zaman Basic parola penceresi açtırmaz (`WWW-Authenticate` göndermez),
dolayısıyla tarayıcı bu başlığı başka bir siteden gelen isteğe kendiliğinden eklemez.

## REST API ile uçtan uca kullanım (YB-02, YB-04)

Arka uç **8081** portunda açılır (Ryu 8080'i kullandığı için). Ollama ve Ryu açık olmalıdır;
adresler `application.properties` dosyasındadır. Uygulama `backend/` klasöründen başlatılmalıdır,
çünkü envanter ve korunan akış dosyaları oraya göre `../datasets/` altında aranır.

| Yöntem ve yol | Ne yapar |
|---|---|
| `POST /api/auth/login` `{"username", "password"}`, `POST /api/auth/logout`, `GET /api/auth/session` | Oturum (arayüz kullanır) |
| `POST /api/auth/password` `{"currentPassword", "newPassword"}` | Kendi parolasını değiştirir |
| `POST /api/intents` `{"text": "..."}` | **Talep Eden.** Niyeti çevirir, ağdaki kurallarla çakışma denetimi yapar, değişiklik kümesi üretir (201) |
| `GET /api/change-sets[?status=PENDING_APPROVAL]` | Kümeler, en yeni önce |
| `GET /api/change-sets/{id}` | Tek küme: kurallar, çakışmalar, etki özeti (`impact`), modelin her denemesi ve ham çıktısı, karar, uygulama kaydı |
| `GET /api/change-sets/{id}/history` | Durum geçmişi (denetim izi): her durum değişikliği, yapan kişi ve zamanı |
| `POST /api/change-sets/{id}/approve` `{"note": "..."}` (gövde isteğe bağlı) | **Ağ Uzmanı.** Ağı yeniden okur, denetimi yineler, ağa uygular |
| `POST /api/change-sets/{id}/reject` `{"note": "gerekçe"}` | **Ağ Uzmanı.** Gerekçeyle reddeder (gerekçe zorunlu) |
| `POST /api/change-sets/{id}/revise` `{"note": "gerekçe"}` | **Ağ Uzmanı.** Düzeltme ister: gerekçe modele verilir, niyet yeniden çevrilir, yeni küme döner (201) |
| `GET /api/network/rules` | Denetleyicide duran kurallar, envanter adlarıyla; her birinin `origin` alanı kuralı koyan küme (IntentACL dışından konduysa `null`) |
| `GET /api/network/inventory`, `GET /api/network/protected-flows` | Envanter ve korunan akışlar |
| `GET /api/network/inventory/state` | Envanter ve sürümü (`version`; dosyadan geliyorsa 0), değiştiren, zaman, özet |
| `PUT /api/network/inventory` `{"baseVersion": n, "objects": [{"name", "type", "value", "description"}]}` | **Yönetici.** Envanteri değiştirir, yeni sürüm döner; `baseVersion` geçerli sürüm değilse 409. `type`: `host`, `alt_ag`, `hizmet` |
| `GET /api/audit[?type=&actor=&before=&limit=]`, `GET /api/audit/types` | **Yönetici.** Denetim kaydı, en yeni önce (`limit` en fazla 500, varsayılan 100); `next` bir sonraki sayfanın `before` değeri |
| `GET /api/change-sets/{id}/controller-calls` | Kümenin onayında denetleyiciye yapılan çağrılar (FR-41) |
| `GET /api/change-sets/{id}/verification` | Kümenin son ağ doğrulaması (`enabled`, `run`, `failed`, `counts`, `results`) |
| `POST /api/change-sets/{id}/verify` | **Ağ Uzmanı.** Uygulanmış kümeyi yeniden doğrular; ajan ayarlı değilse 409, ajana ulaşılamazsa 503 |
| `POST /api/change-sets/{id}/revert` | **Ağ Uzmanı.** Uygulanmış kümenin tersini yapan yeni küme (201); geri alınacak bir şey kalmadıysa 409 |
| `POST /api/change-sets/removal` `{"controllerId": "0000000000000001/7", "reason": "gerekçe"}` | **Ağ Uzmanı.** Ağdaki bir kuralı LLM'e gitmeden kaldırma kümesi (201). Kuralın bütün anahtarlardaki kopyaları silinir; çakışma denetimi ve onay her kümede olduğu gibidir. Arayüzde Ağ ekranındaki **Kaldır** düğmesi. Kimlik ağda yoksa ya da gerekçe boşsa 400 |
| `GET /api/controller-calls[?before=&limit=]` | **Ağ Uzmanı, Yönetici.** Bütün denetleyici çağrıları, en yeni önce |
| `GET /api/settings` | Geçerli ayarlar: LLM (`version`; dosyadan geliyorsa 0), Ryu, görevler ayrılığı |
| `GET /api/settings/llm/models` | **Yönetici.** Sağlayıcıdaki modeller; sağlayıcıya ulaşılamazsa 502 |
| `PUT /api/settings/llm` `{"baseVersion", "model", "temperature", "maxRetries", "timeoutSeconds"}` | **Yönetici.** Model ayarlarını değiştirir, yeni sürüm döner; `baseVersion` geçerli sürüm değilse 409 |
| `GET /api/experiments` | **Yönetici.** Test kümesinin büyüklüğü ve son deneyler |
| `POST /api/experiments` `{"model"?, "limit"?}` | **Yönetici.** Deney başlatır (202); başka bir deney çalışıyorsa 409, test kümesi okunamazsa 503 |
| `GET /api/experiments/{id}`, `POST /api/experiments/{id}/cancel`, `GET /api/experiments/{id}/csv` | **Yönetici.** İlerleme ve sonuçlar; durdurma; cümle başına sonuçlar (CSV) |
| `POST /api/admin/backup` | **Yönetici.** Veritabanının tutarlı bir kopyasını `backend/data/yedekler/` altına yazar |
| `GET /api/users`, `POST /api/users` `{"username", "password", "roles": [...]}` | **Yönetici.** Kullanıcılar; yeni kullanıcı (201) |
| `PUT /api/users/{ad}/roles` `{"roles": [...]}`, `/enabled` `{"enabled": false}`, `/password` `{"newPassword"}` | **Yönetici.** Rol atama, devre dışı bırakma/etkinleştirme, parola belirleme |

Durumlar: `PENDING_APPROVAL` (onay bekliyor), `BLOCKED` (engelleyici çakışma; onaylanamaz, yalnızca
reddedilir), `NEEDS_CLARIFICATION` (model soru sordu), `TRANSLATION_FAILED`, `REJECTED`, `APPLIED`,
`APPLYING` (onaylandı, ağa yazılıyor), `APPLY_FAILED` (yapılanlar geri alındı ya da uygulama yarıda
kesildi; ayrıntı alanına bakın), `OUTDATED` (onaydan önce ağ değişti; niyet yeniden girilmeli),
`REVISED` (uzman düzeltme istedi; `revisedAs` yeni kümenin numarasıdır).
Hata kodları: 400 geçersiz istek, 401 oturum yok, 403 rol yetmiyor ya da görevler ayrılığı ya da CSRF
belirteci eksik, 404 küme yok, 409 bu durumda yapılamaz ya da envanter siz düzenlerken değişti, 502/503 denetleyici hatası (ağ okunamadan
çakışma denetimi yapılmaz).

Örnek (PowerShell'de Türkçe karakterli gövdeyi dosyadan UTF-8 olarak gönderin):

```bash
curl -u ayse:PAROLA -X POST http://localhost:8081/api/intents -H "Content-Type: application/json" \
     -d '{"text":"Block guests from reaching the database server."}'
curl -u uzman:PAROLA -X POST http://localhost:8081/api/change-sets/1/approve
```

17.12.2026'da gerçek Ryu ve Ollama'ya karşı denendi: ekleme niyeti onaylanıp ağa yazıldı, ardından
silme niyetiyle aynı kural kaldırıldı; korunan akışı (yönetim ağından SSH) kesen bir niyet `BLOCKED`
oldu ve onay isteği 409 ile reddedildi. Kalıcılık geldikten sonra: süreç iki kez zorla öldürülüp
açıldı, onay bekleyen kümeler duruyordu; ardından onaylanıp Ryu'ya yazıldı ve silme niyetiyle
kaldırıldı. Aynı denemeler 17.12.2026'da web arayüzünden de yapıldı. Roller geldikten sonra, yine
gerçek Ryu ve Ollama ile: Talep Eden niyet girdi ve onay düğmesini görmedi; Ağ Uzmanı “lab ağı da
engellensin” gerekçesiyle düzeltme istedi, model ikinci kuralı ekledi ve yeni küme onaylanıp ağa yazıldı;
iki rolü olan kullanıcı kendi silme niyetini onaylayamadı (403), başka bir uzman onaylayınca kurallar
kaldırıldı.

## Kalıcılık (YB-17)

Değişiklik kümeleri ve durum geçmişleri SQLite veritabanında saklanır (SRS 2.4: geliştirme ortamında
SQLite): `backend/data/intentacl.db` (uygulamanın çalıştığı klasörün altındaki `data/`; depoya girmez,
klasör yoksa oluşturulur). Tablolar ilk açılışta Flyway göçleriyle kurulur
(`backend/src/main/resources/db/migration/`). Kayıtları sıfırlamak için uygulama kapalıyken
`backend/data/intentacl.db`, `intentacl.db-wal` ve `intentacl.db-shm` dosyalarını silin
(`data/yedekler/` klasörüne dokunmayın). Veritabanı istenmiyorsa `intentacl.store=memory` ile kümeler, kullanıcılar, denetim kaydı ve
envanter sürümleri bellekte tutulur.

| Tablo | İçerik |
|---|---|
| `degisiklik_kumesi` | Her küme bir satır: durum, giren, zamanlar, niyet; kümenin tamamı (denemeler, kurallar, çakışmalar, karar, uygulama kaydı) `govde` sütununda JSON |
| `durum_gecmisi` | Denetim izi: küme ilk kaydedildiğinde ve durumu her değiştiğinde bir satır; satırlar güncellenemez ve silinemez (tetikleyicilerle) |
| `kullanici` | Kullanıcılar: ad, bcrypt özeti, roller, etkinlik |
| `denetim_kaydi` | Denetim kaydı (YB-15): zaman, yapan, adres, olay, hedef, ayrıntı; yalnızca eklenebilir |
| `envanter_surumu` | Envanterin arayüzden kaydedilen sürümleri (UI-08), dosya biçiminde JSON; yalnızca eklenebilir, en büyük numaralı sürüm geçerlidir |
| `uygulama_kaydi` | Denetleyici çağrıları (FR-41, SRS Çizelge 2.23): yazmalar ve başarısız çağrılar, kümesiyle; yalnızca eklenebilir |
| `dogrulama_sonucu` | Ağ doğrulaması (FR-38): küme, koşu numarası, değişiklik, deneme (kaynak host, hedef, protokol, port), beklenen, gözlenen, sonuç, açıklama; yalnızca eklenebilir |
| `llm_ayari` | Model ayarlarının arayüzden kaydedilen sürümleri (UI-10): sağlayıcı, model, sıcaklık, yeniden deneme, zaman aşımı; yalnızca eklenebilir |

**Yedek** (uygulama çalışırken, tek çağrı):

```bash
curl -u yonetici:PAROLA -X POST http://localhost:8081/api/admin/backup
# {"file":".../backend/data/yedekler/intentacl-20261217-163653-404.db","bytes":36864,"at":"..."}
```

Yedek önce `.yaziliyor` uzantılı geçici dosyaya yazılır, bitince adı verilir; yarım kalan bir yedek
geçerli yedek adıyla görünmez. Geri yükleme: uygulamayı kapatın, `backend/data/intentacl.db` dosyasını (yanındaki `-wal` ve `-shm`
dosyalarıyla birlikte) kaldırın, yedeği `backend/data/intentacl.db` adıyla yerine koyun.

**Çökmeye dayanıklılık.** Bağlantı adresi `synchronous=FULL` ve `journal_mode=WAL` içerir: onaylanan
her yazma diske işlenir. Ağa yazarken uygulama kapanırsa (süreç öldürülürse) küme `APPLYING`
durumunda kalır; bir sonraki açılışta `APPLY_FAILED` yapılır ve ağın elle denetlenmesi istenir.
Uygulama kaydı her adımdan sonra yazıldığı için hangi adımların yapıldığı kayıttadır.

İlk sürüm H2 kullanıyordu; gerçek ortamda süreç birkaç kez öldürülüp yeniden açılınca onaylanmış
kayıtlar kayboldu ve yabancı anahtar dizini tablodan ayrıştı. `CrashDurabilityTest` bu durumu
yeniden üretir (ayrı bir JVM kayıt yazar ve `Runtime.halt` ile kendini durdurur, üç tur); SQLite
ile geçer.

SRS veritabanı gereksinimleri (Çizelge 2.24):

| Kimlik | Durum |
|---|---|
| DB-01 yabancı anahtarlar | Karşılandı: `durum_gecmisi` → `degisiklik_kumesi`; SQLite'ta bağlantı başına açılır (`foreign_keys=true`), açılışta denetlenir |
| DB-02 onay ve uygulama tek işlemde | **Bilerek farklı:** ağa yazma veritabanı işleminin içine alınamaz (denetleyici geri alınamaz). Bunun yerine her kayıt (küme + geçmiş satırı) tek işlemde yazılır, ağa yazmadan önce `APPLYING` kaydedilir ve yarıda kalan küme açılışta yakalanır |
| DB-03 zamanlar UTC | Karşılandı: UTC ISO-8601 metin olarak saklanır; arayüz İstanbul saatiyle gösterir |
| DB-04 göç aracı | Karşılandı: Flyway |
| DB-05 fiziksel silme yok | Karşılandı: kayıt silinmez, geçmiş değiştirilemez (veritabanı tetikleyicileri); ret ve iptal durum alanıyla |
| DB-06 tek komutla yedek | Karşılandı: `POST /api/admin/backup` (SQLite `VACUUM INTO`, çalışırken tutarlı kopya) |

SRS Çizelge 2.23'teki diğer varlıklar (kullanıcı, çeviri denemesi, aday kural, çakışma, onay)
ayrı tablolar yerine kümenin JSON gövdesinde durur; yalnızca uygulama kaydı (`uygulama_kaydi`,
denetleyici çağrıları) henüz veritabanına yazılmıyor, günlüğe yazılıyor.

## Ağ ortamı (Ryu + Mininet)

Ubuntu 22.04 sanal makinesinde çalışır. Kurulum, çalıştırma sırası ve rest_firewall API davranışı: `docs/ryu-deneme-notlari.md`.

```bash
# Terminal 1
source ~/ryu-env/bin/activate
ryu-manager ryu.app.rest_firewall

# Terminal 2 (agent/ klasöründe; doğrulama ajanı 8000'de açılır)
sudo python3 intentacl_topo.py            # --port 8000, --no-cli
# ya da büyük kampüs ağı: 9 anahtar (çekirdek, 2 dağıtım, 6 erişim), 30 host
sudo python3 intentacl_topo_buyuk.py      # envanter: datasets/buyuk-envanter/envanter.json
```

Büyük ağda arka uç `--intentacl.context.inventory-file=datasets/buyuk-envanter/envanter.json` ile
başlatılır; bu envanter özgün 18 nesneyi aynen içerir, adresleri topolojidekilerle aynıdır. Her kural
`switch-id=all` ile dokuz anahtarın hepsine yazılır (`docs/test-kanitlari.md` 7.8).

Ajanı Windows'taki arka uca açmak için VM çalışırken bir kez port yönlendirmesi eklenir ve arka uç
ajan adresiyle başlatılır:

```powershell
& "C:\Program Files\Oracle\VirtualBox\VBoxManage.exe" controlvm intentacl-vm natpf1 "dogrulama-ajani,tcp,127.0.0.1,8000,,8000"
java -jar backend/target/backend-0.0.1-SNAPSHOT.jar --intentacl.verification.agent-url=http://127.0.0.1:8000
```

## Ryu bağdaştırıcısı (YB-12)

`com.intentacl.adapter` paketi, ara temsildeki kuralları Ryu `rest_firewall` çağrılarına çevirir.
Ayarlar `application.properties` dosyasındadır (`intentacl.ryu.base-url`, `switch-id`, `timeout`).

Her REST çağrısı bir `ControllerCall` olarak kaydedilir (denetleyici, istek, yanıt, HTTP durumu,
başarı, süre, zaman) ve günlüğe basılır (SRS FR-40). Gövdeleri de görmek için:
`logging.level.com.intentacl.adapter.cagri=DEBUG`. Bu çağrı kaydı henüz veritabanına yazılmıyor
(`uygulama_kaydi` tablosu); değişiklik kümesinin kendi uygulama kaydı ise yazılıyor (YB-17).

**Testler sanal makine gerektirmez.** `datasets/bagdastirici/` altındaki 34 vaka, bağdaştırıcıyı
gerçek HTTP üzerinden, `docs/ryu-deneme-notlari.md` 6. bölümünde kaydedilmiş Ryu yanıtlarını dönen
sahte bir sunucuya karşı çalıştırır; her vakada gönderilen istekler (gövdedeki alan sırası dahil),
dönen kurallar, hata iletisi ve çağrı kayıtları karşılaştırılır. Biçim ve vaka ekleme:
`datasets/bagdastirici/README.md`.

Gerçek Ryu'ya karşı entegrasyon testi yalnızca adres verilince çalışır (yoksa atlanır):

```bash
./mvnw -pl backend -am test -Dtest=RyuIntegrationTest \
    "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"
```

Kuralları ağa uygulayıp **bırakmak** (sonra Mininet'te trafikle denemek) için deneme aracı:

```bash
./mvnw -pl backend -am test -Dtest=RyuPlaygroundTest \
    "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"
```

Kuralları `backend/playground/uygulama-deneme.json` dosyasına envanter adlarıyla yazarsınız. Araç
önce ağda duran kuralları denetleyiciden okuyup adayları **çakışma denetiminden** geçirir; engelleyici
çakışma varsa ağa hiçbir şey yazmaz (FR-22). Temizse uygular, ağdaki kuralların önce/sonra listesini ve
her trafik örneği için Mininet'te çalıştırılacak komutla beklenen sonucu yazdırır. Böylece
"kural → çakışma denetimi → ağa uygulama" zinciri elle uçtan uca denenebilir.
Ayrıntılar: `backend/playground/README.md`.

Sanal makine NAT modunda olduğu için host'tan Ryu'ya erişim bir port yönlendirmesi gerektirir
(bir kez, `docs/ryu-deneme-notlari.md` 2.2):

```powershell
VBoxManage controlvm intentacl-vm natpf1 "ryu-rest,tcp,127.0.0.1,8080,,8080"
```

SDD'ye göre farklar: öncelik 0 yerine **1** ile varsayılan izin kuralı eklenir ve IntentACL
kuralları 2–65533 aralığındadır; `dl_type=IPv4` her kurala eklenir; port aralıkları port başına bir
denetleyici kuralına bölünür; `rule_id` yanıttaki `details` metninden okunur. Gerekçeleri
`docs/ryu-deneme-notlari.md` 6.5 ve 8. bölümlerindedir.

## Tek bir niyet cümlesini deneme

Zinciri gözle görmek için (ölçüm değil): cümle → modelin ham ara temsili → doğrulama → adların
adreslere çözülmesi → çakışma denetimi → Ryu'ya gidecek istek. Ağa hiçbir şey yazılmaz.

```
ollama serve
.\mvnw.cmd -pl backend -am test -Dtest=CeviriPlaygroundTest "-Dintentacl.deney.adres=http://localhost:11434" "-Dintentacl.niyet=Block all ssh access to the web server."
```

`-Dintentacl.niyet` verilmezse `backend/playground/ceviri-deneme.json` dosyasındaki cümleler
çevrilir; ağdaki kurallar ve korunan akışlar da o dosyada tanımlanır. Rapor ekrana yazılır ve
UTF-8 kopyası `backend/target/ceviri-deneme.txt` dosyasına konur.

Sanal makine çalışıyorsa `-Dintentacl.ryu.base-url=http://127.0.0.1:8080` eklenince aynı araç
kuralları **gerçek ağa uygular ve ağda bırakır**; o zaman çakışma denetiminin tabanı denetleyiciden
okunur ve engelleyici çakışma varsa ağa hiçbir kural yazılmaz (FR-22). Böylece cümleden ağa kadar
bütün zincir tek komutta çalışır. Ayrıntı: `backend/playground/README.md`.

## Çeviri deneyini çalıştırma

En kolayı arayüzdür: Yönetici olarak **Deneyler** sekmesi (yukarıda “Deneyler”). Aynı ölçüm komut
satırından da yürütülebilir. Varsayılan derlemede **atlanır**; yerel bir model gerektirir:

```
ollama serve
ollama pull qwen2.5:7b-instruct
./mvnw -pl backend -am test -Dtest=TranslationExperimentTest -Dintentacl.deney.model=qwen2.5:7b-instruct
```

Rapor `backend/target/ceviri-raporu/` altına yazılır: `ceviri-raporu.md` (özet çizelgeler, doğruluk
oranı, kalıba göre dağılım, gecikme) ve `ceviri-sonuclari.json` (her denemenin ham kaydı).

Deneyi kurarken bütün kümeyi beklememek için `-Dintentacl.deney.sinir=10` verilebilir; sınırlı
koşunun sonucu rapora yazılmaz. Ölçüm gürültüsü 200 cümlede ±3 cümle olduğundan, iki koşuyu
karşılaştırmadan önce bu hata payı göz önünde tutulmalıdır (bkz. `datasets/ceviri/sonuclar/OKU.md`).

Başka bir sağlayıcı için `-Dintentacl.deney.saglayici=openai -Dintentacl.deney.adres=...` verilir ve
API anahtarı `INTENTACL_LLM_API_KEY` ortam değişkeninden okunur; anahtar koda ya da ayar dosyasına
yazılmaz.

Uygulamanın kendi ayarları `backend/src/main/resources/application.properties` içindeki
`intentacl.llm.*` anahtarlarıyla verilir.

## Çakışma denetleyicisi: SDD 5.5'e göre farklar

1. **Varsayılan politika kuralı (öncelik 1) denetime katılmaz.** Ryu'da öncelik 0 kullanılamadığı için varsayılan "izin ver" kuralı öncelik 1 ile eklenir; IntentACL kuralları 2–65533 aralığındadır.
2. **Gereksizlik iyileştirmesi.** Düşük öncelikli bir kural, aynı eylemli yüksek öncelikli kuralı kapsıyorsa, yüksek öncelikli kural ancak iki kuralın öncelikleri arasında (**sınırlar dahil**) onunla kesişen ve farklı eylemli başka bir kural yoksa gereksiz sayılır. Sınırdaki, yani iki kuraldan biriyle aynı öncelikteki ters kural da sayılır; çünkü o durumda kuralın eklenmesi kararı belirsizleştirir veya belirsizliği giderir, yani ağın davranışını değiştirir. Aday kurallar için gereksizliğin anlamı: "bu kuralı eklemek ağın hiçbir trafik için kararını değiştirmiyor." SRS Çizelge 2.9'daki "kaldırılması davranışı değiştirmez" ifadesinin "eklenmesi davranışı değiştirmez" olarak güncellenmesi önerilir.
3. **Doğrudan çelişki**, SDD'deki algoritmaya uygun olarak aynı öncelikte kesişen (yalnızca birebir aynı olan değil) farklı eylemli kuralları kapsar. SRS Çizelge 2.9'daki tanım buna göre güncellenmelidir.
4. **"any" protokolü** TCP, UDP, ICMP ve diğer IP protokollerini kapsar; "tcp + udp + icmp" kuralları birlikte "any" kuralını kapsamış sayılmaz.
5. **Bilinen sınır:** Bir kuralın birden fazla kuralın birleşimiyle gölgelenmesi tespit edilmez (yalnızca kural çiftleri incelenir).
6. **Aday-aday çakışmasında roller.** İki aday kural çakıştığında, kimliği alfabetik olarak önce gelen "aday", diğeri "diğer" olarak raporlanır. Böylece sonuç, adayların listede hangi sırayla verildiğine bağlı olmaz (NFR-REL-01).
8. **Silme niyetleri (SRS FR-14).** Ara temsil kuralına isteğe bağlı `"islem": "ekle" | "sil"` alanı eklendi (yazılmazsa `ekle`). Silinecek kurallar `ConflictContext.deletedRules` ile verilir; aday kurallar silinecek kurallarla karşılaştırılmaz. Ayrıca `DeletionImpactCheck`, bir izin kuralının silinmesiyle altındaki bir ret kuralının açığa çıkıp korunan bir akışı engelleyip engellemeyeceğini denetler ve bunu engelleyici **korunan akış ihlali** olarak raporlar. Denetim tutucudur ama ihlal kaçırmaz: 3000 rastgele silme senaryosunda bağımsız doğrulayıcının bulduğu 382 ihlalin tamamını yakalamış, bu senaryolarda fazladan uyarı da vermemiştir (`DeletionOracleDifferentialTest`). Silinen ret kuralları denetlenmez; ret kuralını kaldırmak hiçbir trafiği engellemez.
7. **Bilinen sınır (gereksizlik, tutucu):** Denetleyici kuralları çift çift incelediği için, bir kuralın gereksiz olduğu ancak üç veya daha fazla kurala birlikte bakınca anlaşılıyorsa gereksizlik uyarısını vermeyebilir. Tipik örnek: iki aynı eylemli kuralın arasında ters eylemli bir kural vardır, ama bu ters kural da başka bir aynı eylemli kural tarafından tamamen örtülür ve trafiğe hiç ulaşmaz; denetleyici aradaki ters kuralı görüp temkinli davranır. Bu durum kuralların aynı öncelikte olmasına bağlı değildir. Yanlış uyarı vermez; yalnızca uyarı düzeyini etkiler. 3000 rastgele çok kurallı senaryonun 12'sinde görülmüştür; kaçırılan 14 uyarının 11'inde aynı kural başka bir çift üzerinden zaten gereksizlik uyarısı alır.

Testler: SRS Çizelge 3.1'deki 5 örnek, SRS 3.1 örneği, korunan akış, belirlenimcilik, performans (NFR-PER-01) ve her türden 100 sentetik vaka (NFR-REL-02).
Bunlara ek olarak `datasets/cakisma/` altındaki 233 vaka, dosyadan okunup çalıştırılır ve her biri denetleyiciden bağımsız
bir doğrulayıcıyla (`SemanticOracle`) karşılaştırılır; 3000 rastgele kural çiftinde de denetleyici ile doğrulayıcı
karşılaştırılır. Ayrıntılar: `datasets/cakisma/README.md`.

# Bağdaştırıcı test vakaları (YB-12)

Bu klasördeki JSON dosyaları, Ryu `rest_firewall` bağdaştırıcısının sözleşmesini sınar: ara temsildeki
bir kuraldan hangi HTTP isteğinin üretildiğini, Ryu'nun yanıtından hangi kuralların okunduğunu ve hata
durumlarında ne olduğunu.

Vakaları çalıştıran motor: `backend/src/test/java/com/intentacl/adapter/dataset/`.
Yeni vaka eklemek için Java yazmak gerekmez, bu klasördeki bir dosyaya kayıt eklemek yeter.

```
.\mvnw.cmd -pl backend -am test -Dtest=AdapterDatasetTest
```

Rapor: `backend/target/bagdastirici-raporu/rapor.md` ve `rapor.json`.

## Testler gerçek Ryu'ya mı bağlanıyor?

Hayır. Bağdaştırıcı gerçek HTTP üzerinden konuşur, ama karşısında `RyuStubServer` vardır: bu klasördeki
dosyalarda yazan yanıtları sırayla döner. Yanıtların tamamı `docs/ryu-deneme-notlari.md` 6. bölümünde
gerçek Ryu'dan kaydedilmiş çıktılardır. Böylece testler sanal makine kapalıyken, örneğin Windows'ta
`.\mvnw.cmd verify` sırasında da çalışır.

Gerçek Ryu'ya karşı çalışan sınama ayrıdır ve yalnızca adres verilince çalışır:

```
.\mvnw.cmd -pl backend -am test -Dtest=RyuIntegrationTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"
```

## Her vakada denetlenen beş şey

1. **Gönderilen istekler** beklenenle birebir aynı mı: yöntem, yol, gövde ve gövdedeki **alan sırası**.
   Alan sırası da karşılaştırılır, çünkü aynı kural her zaman aynı gövdeyi üretmelidir (SRS NFR-REL-01).
2. **İşlemin döndürdüğü denetleyici kuralları** beklenenle aynı mı.
3. **Beklenen sonuç** (başarılı / hata) ve hata iletisinde beklenen metnin geçmesi.
4. **Her HTTP isteği için bir çağrı kaydı** tutulmuş mu (SRS FR-40). Kayıtlar rapora da yazılır.
5. **Vakadaki hazır yanıtların tamamı kullanılmış mı.** Artan yanıt, beklenenden az istek gönderildiği
   anlamına gelir.

## Dosya biçimi

```json
{
  "bicim_surumu": 1,
  "aciklama": "Dosyanın neyi sınadığı",
  "kaynak": "docs/ryu-deneme-notlari.md 6.1",
  "vakalar": [ ... ]
}
```

| Alan | Zorunlu | Açıklama |
|---|:---:|---|
| `bicim_surumu` | ✔ | Şu an `1` |
| `aciklama` | | Dosyanın özeti |
| `kaynak` | | Yanıtların alındığı belge ve bölüm |
| `vakalar` | ✔ | Vaka listesi |

### Vaka alanları

| Alan | Zorunlu | Açıklama |
|---|:---:|---|
| `ad` | ✔ | Dosya içinde tek olmalı; test adı olarak görünür |
| `aciklama` | | Vakanın neyi sınadığı |
| `islem` | ✔ | `etkinlestir`, `hazirla`, `listele`, `ekle` veya `sil` |
| `kural` | yalnızca `ekle` | Ara temsil kuralı |
| `denetleyici_kurali` | yalnızca `sil` | Silinecek kural (`anahtar` ve `kural_no` ile) |
| `yanitlar` | ✔ | Sahte sunucunun sırayla döneceği yanıtlar |
| `beklenen_istekler` | ✔ | Bağdaştırıcının göndermesi beklenen istekler, sırayla |
| `beklenen_kurallar` | | İşlemin döndürmesi beklenen denetleyici kuralları (varsayılan: boş) |
| `beklenen_sonuc` | ✔ | `basarili` veya `hata` |
| `beklenen_hata` | `hata` ise | Hata iletisinde geçmesi beklenen metin |
| `beklenen_ulasilabilir` | | `false` ise denetleyiciye hiç ulaşılamadığı beklenir |

### Kural alanları

Ara temsil kuralı (`kural`): `oncelik`, `eylem` (`izin`/`ret`), `kaynak`, `hedef` (CIDR veya `any`),
`protokol` (`tcp`/`udp`/`icmp`/`any`), `hedef_port` (tek port, aralık veya `any`); `id` isteğe bağlıdır.

Denetleyici kuralı (`denetleyici_kurali`, `beklenen_kurallar`): aynı alanlar, ek olarak `anahtar`
(switch_id) ve `kural_no` (rule_id). `id` verilmezse `kural_no` kullanılır.

### Yanıt alanları

| Alan | Açıklama |
|---|---|
| `http` | Durum kodu |
| `govde` | JSON gövde (nesne veya liste olarak yazılır) |
| `govde_metin` | Düz metin gövde. Ryu geçersiz istekte düz metin döner (6.4) |
| `icerik_turu` | Varsayılan: `govde` için `application/json`, `govde_metin` için `text/plain` |

`govde` ve `govde_metin` alanlarından tam olarak biri verilmelidir.

## Yükleyici katıdır

Bilinmeyen alan, eksik zorunlu alan, aynı dosyada yinelenen vaka adı, işleme uymayan alan
(`ekle` olmayan bir vakada `kural` gibi) ya da geçersiz bir kural, vaka çalıştırılmadan hata verir.
Böylece dosyadaki bir yazım hatası sessizce yanlış bir teste dönüşmez.

## Dosyalar

| Dosya | Vaka | İçerik |
|---|---:|---|
| `ryu-hazirlik.json` | 8 | Modülün etkinleştirilmesi (zaten açık olması, bağlı anahtar olmaması), varsayılan politika kuralı (öncelik 1) |
| `ryu-ekleme.json` | 7 | Ara temsil → `rest_firewall` isteği; port aralığının bölünmesi; iki anahtar |
| `ryu-listeleme.json` | 6 | Ryu çıktısının okunması; ağ maskesinin CIDR'e çevrilmesi |
| `ryu-silme.json` | 3 | Silme isteğinin kuralın anahtarına gitmesi; olmayan kural |
| `ryu-hatalar.json` | 9 | Düz metin 400 yanıtları, okunamayan gövde, eksik `rule_id`, geri alma |

## Sınanan davranışlar ve kaynakları

| Davranış | Kaynak |
|---|---|
| Her kurala `dl_type: IPv4` eklenir | ryu-deneme-notlari 6.5/1 |
| `rule_id` tahmin edilmez, `details` metninden okunur | 6.5/2 |
| Ryu'dan okunan adres CIDR'e çevrilir | 6.5/3 |
| Kural kimliği `switch_id` + `rule_id`; sayaç anahtar başına | 6.5/5 |
| `DELETE` isteği `all` yerine kuralın anahtarına gider | 6.5/5, 6.5/6 |
| Port aralığı port başına bir kurala bölünür | 6.5/7 |
| HTTP 200 olsa da `result` alanı denetlenir | 6.4 |
| Geçersiz istekte gövde düz metindir | 6.4 |
| Bir anahtarda hata çıkarsa diğerine eklenen kural geri alınır | 6.4, SRS FR-33 |
| Varsayılan politika kuralı öncelik 1'dedir, 0 kullanılamaz | 3.3, 3.4 |
| Modül zaten açıksa etkinleştirme hata sayılmaz (hazırlık yinelenebilir) | SDD Çizelge 4.2 |
| Denetleyiciye bağlı anahtar yoksa açıkça hata verilir | 5 |

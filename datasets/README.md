# Test kümeleri

## 1. Çeviri test kümesi (SRS FR-42 – FR-46)

Yöntem "önce cevap": doğru cevaplar (beklenen kurallar) kurgu yoluyla bir betikle üretilir; yapay zekaya yalnızca bu kuralları anlatan niyet cümleleri yazdırılır; her cümle elle kontrol edilir.

### Dosyalar

| Dosya | İçerik |
|---|---|
| `envanter.json` | Test kümesinin dayandığı sabit ağ envanteri (18 nesne) |
| `ceviri/beklenen-v1.json` | 100 vakanın beklenen LLM çıktısı (Ek A şemasına uygun) |
| `ceviri/uretim-girdisi-v1.json` | Cümle üretecek yapay zekaya verilecek girdi (25'lik 4 parti) |
| `ceviri/uretilen/parti-NN.json` | Yapay zekanın ürettiği cümleler |
| `ceviri/uretilen/MODEL.txt` | Cümleleri üreten modelin adı ve tarihi |
| `ceviri/ceviri-test-v1.json` | Birleştirilmiş test kümesi; her cümle için bir satır ve kontrol durumu |
| `tools/generate_expected.py` | Beklenen cevapları üretir |
| `tools/niyet-uretim-istemi.md` | Cümle üretme istemi |
| `tools/make_prompt.py` | İstemi her parti için doldurup `ceviri/istemler/` altına yazar |
| `tools/build_testset.py` | Cümleleri beklenen cevaplarla birleştirir, sorunlu cümleleri listeler |
| `tools/review.py` | Cümleleri tek tek gösterip elle kontrol ettirir |

### Kalıplar (100 vaka)

| Kalıp | Vaka | Örnek |
|---|---|---|
| tam_engelleme | 15 | ret guest_net → accounting (her şey) |
| tek_hizmete_izin | 20 | izin guest_net → web_server https + ret guest_net → web_server (her şey) |
| hizmet_engelleme | 15 | ret lab_net → db_server mysql |
| iki_yonlu_engelleme | 6 | ret guest_net → lab_net + ret lab_net → guest_net |
| herkese_hizmet_engelleme | 8 | ret any → db_server ssh |
| icmp_engelleme | 8 | ret staff_net → mail_server icmp |
| silme | 12 | 3 aktif kuraldan birinin kaldırılması |
| belirsiz_niyet | 8 | "Muhasebe sunucusunu daha güvenli yap" → beklenen: belirsiz |
| bilinmeyen_ad | 8 | Envanterde olmayan bir ad (hr_net, printer...) → beklenen: belirsiz |

### Adımlar

1. Beklenen cevapları üret (zaten üretildi; envanter veya kalıplar değişirse tekrar çalıştırın):
   ```
   python datasets/tools/generate_expected.py
   ```
2. Her parti için yapıştırmaya hazır istemi üretin:
   ```
   python datasets/tools/make_prompt.py all
   ```
   `ceviri/istemler/parti-01.txt` … `parti-04.txt` dosyalarının her birini ayrı bir sohbette yapay zekaya yapıştırın; yanıtları `ceviri/uretilen/parti-01.json` … `parti-04.json` olarak kaydedin. Kullandığınız modeli `ceviri/uretilen/MODEL.txt` dosyasına yazın.
3. Birleştirin ve uyarıları düzeltin:
   ```
   python datasets/tools/build_testset.py
   ```
4. Elle kontrol (her seferinde istediğiniz kadar; kararlar kaydedilir):
   ```
   python datasets/tools/review.py 15
   ```

Deneylerde yalnızca `kontrol = "uygun"` olan satırlar kullanılır. İsteme konan örnek niyet–kural çiftleri (SRS FR-04) bu kümeden alınmamalıdır.

### Değerlendirme notları

- Öncelik değerleri (1000, 1100) yalnızca göreli sıra olarak karşılaştırılır.
- `gerekce` ve `soru` metinleri karşılaştırılmaz.
- Belirsiz vakalarda yalnızca sonucun BELİRSİZ olması beklenir. Bilinmeyen ad vakalarında LLM bir kural üretse bile doğrulayıcı adı bulamayacağı için sonuç yine BELİRSİZ olur (SDD Çizelge 4.2).

## 2. Çakışma test kümesi (SRS FR-47, NFR-REL-02)

Kodla, kurgu yoluyla üretilir; LLM kullanılmaz. Vaka dosyaları `cakisma/` altındadır; biçim ve
vaka ekleme `cakisma/README.md` içinde anlatılmıştır. Üretici:
`core/src/test/java/com/intentacl/conflict/SyntheticCaseGenerator.java`, dışa aktaran
`core/src/test/java/com/intentacl/conflict/dataset/SyntheticDatasetExporter.java`.

```
.\mvnw.cmd -pl core test -Dtest=ConflictDatasetTest
```

## 3. Bağdaştırıcı test kümesi (YB-12)

Ryu `rest_firewall` bağdaştırıcısının sözleşmesini sınar: ara temsilden hangi HTTP isteğinin
üretildiği, Ryu yanıtından hangi kuralların okunduğu ve hata yolları. Vaka dosyaları
`bagdastirici/` altındadır; biçim ve vaka ekleme `bagdastirici/README.md` içinde anlatılmıştır.
Yanıtlar `docs/ryu-deneme-notlari.md` 6. bölümünde gerçek Ryu'dan kaydedilmiştir, bu yüzden
testler sanal makine kapalıyken de çalışır.

```
.\mvnw.cmd -pl backend -am test -Dtest=AdapterDatasetTest
```

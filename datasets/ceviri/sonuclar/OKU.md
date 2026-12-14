# Çeviri deneyi sonuçları

Bu klasör, `TranslationExperimentTest` ile **gerçekten ölçülmüş** koşuların raporlarını tutar.
Dosyalar elle düzenlenmez; koşudan sonra `backend/target/ceviri-raporu/` altından kopyalanır.

Adlandırma: `<model>-istem-<sürüm>.md` ve aynı adın `.json` karşılığı. JSON dosyası her denemenin
ham kaydını içerir (SRS FR-13: sağlayıcı, model, istem sürümü, ham çıktı, gecikme, token, maliyet).

| Dosya | Model | İstem | Doğruluk | Tarih |
|---|---|---|---:|---|
| `qwen2.5-7b-instruct-istem-v1` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v1 | **%65,5** (131/200) | 14.12.2026 |
| `qwen2.5-7b-instruct-istem-v2` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v2 | **%68,5** (137/200) | 14.12.2026 |

Koşu ortamı: RTX 3070 Laptop (8 GB VRAM), sıcaklık 0, en fazla iki yeniden deneme.
Ortanca gecikme 2570 ms, sağlayıcı hatası 7/200 (%3,5).


## İstem sürümleri arasındaki fark

v2, v1'de ölçülen üç başarısızlığa karşı yazıldı. Sonuç beklendiği gibi çıkmadı ve bu, raporda
anlatılmaya değer bir bulgudur: **istem değişiklikleri toplanabilir değildir.** Bir kalıbı düzeltmek
için eklenen cümle başka bir kalıbı bozabilir.

| Kalıp | v1 | v2 | Değişim |
|---|---:|---:|---|
| belirsiz_niyet | %18,8 | %87,5 | **+68,7** |
| bilinmeyen_ad | %81,3 | %93,8 | +12,5 |
| herkese_hizmet_engelleme | %87,5 | %100,0 | +12,5 |
| hizmet_engelleme | %90,0 | %100,0 | +10,0 |
| iki_yonlu_engelleme | %83,3 | %91,7 | +8,4 |
| tam_engelleme | %96,7 | %100,0 | +3,3 |
| icmp_engelleme | %100,0 | %93,8 | −6,2 |
| tek_hizmete_izin | %17,5 | %10,0 | **−7,5** |
| silme | %50,0 | %8,3 | **−41,7** |
| Sağlayıcı hatası | 7 | 0 | −7 |

Üç gözlem:

1. **Belirsizlik listesi çok işe yaradı** (%18,8 → %87,5). Kural yazmaya yetmeyen ifadeleri tek tek
   saymak, modelin belirsiz isteklerden kural uydurmasını büyük ölçüde durdurdu. Bu, projenin en
   kritik davranışıdır: IntentACL'in önermesi, modelin bilmediğinde soru sormasıdır.

2. **`tek_hizmete_izin`: bir hata düzeldi, yerine başkası geldi.** v1'de ret kuralının hedefi
   yanlıştı ("any"); v2'de hedef düzeldi ama bu sefer model öncelik sırasını ters verdi — ret
   kuralına daha büyük sayı koydu, yani izin kuralı hiç değerlendirilmez. Toplam oran bu yüzden
   düştü, oysa kuralların kendisi v1'dekinden daha doğru.

3. **`silme`: olumsuz talimat, yasakladığı davranışı tetikledi.** v2'ye "yeni bir izin kuralı YAZMA"
   eklendi; model bunun ardından daha çok izin kuralı yazdı (kimi cümlede hem izin hem ret). Ayrıca
   "uyan kural yoksa belirsiz" cümlesi aşırı tetiklendi: 22 yanlışın 11'i belirsiz döndü. Olumsuz
   yönergenin yerine kuralın olduğu gibi kopyalanmasını isteyen olumlu bir yönerge denenmelidir.

### Yöntem üzerine uyarı

v2 ve sonraki sürümler, **aynı 200 cümlede ölçülen** başarısızlıklara bakılarak yazıldı. Ayrı bir
sınama kümesi tutulmadığı için bu oranlar iyimserdir: istem, üzerinde ölçüldüğü kümeye uydurulmuş
olabilir. Yansız bir tahmin için vakaların bir bölümü ayrılıp istem yazımında hiç kullanılmamalıdır.
Bu sınırlama raporda açıkça belirtilmelidir; gizlenirse sayı olduğundan iyi görünür.

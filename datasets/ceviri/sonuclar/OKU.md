# Çeviri deneyi sonuçları

Bu klasör, `TranslationExperimentTest` ile **gerçekten ölçülmüş** koşuların raporlarını tutar.
Dosyalar elle düzenlenmez; koşudan sonra `backend/target/ceviri-raporu/` altından kopyalanır.

Adlandırma: `<model>-istem-<sürüm>.md` ve aynı adın `.json` karşılığı. JSON dosyası her denemenin
ham kaydını içerir (SRS FR-13: sağlayıcı, model, istem sürümü, ham çıktı, gecikme, token, maliyet).

| Dosya | Model | İstem | Doğruluk | Tarih |
|---|---|---|---:|---|
| `qwen2.5-7b-instruct-istem-v1` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v1 | **%65,5** (131/200) | 14.12.2026 |
| `qwen2.5-7b-instruct-istem-v2` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v2 | **%68,5** (137/200) | 14.12.2026 |
| `qwen2.5-7b-instruct-istem-v3` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v3 | **%63,5** (127/200) | 14.12.2026 |
| `qwen2.5-7b-instruct-istem-v3-tekrar` | aynı model, **aynı istem (v3)**, ikinci koşu | v3 | **%62,0** (124/200) | 14.12.2026 |

Kullanılan istem sürümü **v2**'dir: ölçülen en iyi sonucu o verdi.

Koşu ortamı: RTX 3070 Laptop (8 GB VRAM), sıcaklık 0, en fazla iki yeniden deneme.
Ortanca gecikme 2570 ms, sağlayıcı hatası 7/200 (%3,5).


## Ölçümün yinelenebilirliği (hata payı)

Hiçbir sayı, hata payı bilinmeden karşılaştırılamaz. Bunun için **aynı istem (v3) iki kez
koşuldu**, tek karakter değiştirilmeden:

| Koşu | Doğruluk |
|---|---:|
| v3, birinci | %63,5 (127/200) |
| v3, ikinci | %62,0 (124/200) |

Fark **3 cümle**. Sıcaklık 0 olmasına karşın koşular birebir aynı çıkmıyor; sebebi GPU üzerinde
kayan nokta işlemlerinin sıraya göre değişmesidir (yakın olasılıklı iki belirteç arasında seçim
değişebilir). Dolayısıyla **200 cümlede ±3 cümleden (±%1,5) küçük farklar bulgu sayılmamalıdır.**

Bu ölçüme göre:

- v2 ile v3 arasındaki 10 cümlelik fark gürültünün üstündedir, **gerçektir**.
- v1 ile v2 arasındaki 6 cümlelik fark gürültünün yaklaşık iki katıdır; muhtemelen gerçektir ama
  zayıf bir kanıttır, tek başına güçlü bir iddiaya dayanak yapılmamalıdır.
- Tekrar koşusunda `belirsiz_niyet` ve `iki_yonlu_engelleme` kalıpları **hiç oynamadı** (8-8 ve
  6-6). Bu iki kalıptaki büyük değişimler bu yüzden gürültüyle açıklanamaz.

Gelecek koşularda hata payını daraltmak için istek gövdesine sabit bir `seed` eklenebilir; yine de
GPU kaynaklı değişkenliği tümüyle ortadan kaldırmaz.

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

v3, v2'de geri tepen iki değişikliği geri almak için yazıldı ve **daha da kötü sonuç verdi**
(%63,5). Üstelik v3'te hiç dokunulmayan kalıplar da bozuldu: belirsizlik listesi v2 ile v3 arasında
harfi harfine aynı olmasına rağmen `belirsiz_niyet` %87,5'ten %50'ye, `iki_yonlu_engelleme` %91,7'den
%50'ye düştü. Yinelenebilirlik ölçümü bu düşüşlerin gürültü olmadığını gösteriyor.

**En önemli bulgu budur: istem düzenlemelerinin etkisi yerel değildir.** 4. ve 7. maddelerde yapılan
bir değişiklik, 8. maddedeki belirsizlik davranışını bozdu. Yani istem, maddeleri ayrı ayrı
iyileştirilebilecek bir liste gibi davranmıyor; bir bütün olarak davranıyor. Bu, küçük modellerle
çalışırken her değişikliğin **bütün kümede** yeniden ölçülmesi gerektiği anlamına gelir.

| Kalıp | v1 | v2 | v3 |
|---|---:|---:|---:|
| belirsiz_niyet | %18,8 | **%87,5** | %50,0 |
| bilinmeyen_ad | %81,3 | **%93,8** | %75,0 |
| herkese_hizmet_engelleme | %87,5 | **%100,0** | %81,3 |
| hizmet_engelleme | %90,0 | **%100,0** | %96,7 |
| icmp_engelleme | **%100,0** | %93,8 | **%100,0** |
| iki_yonlu_engelleme | %83,3 | **%91,7** | %50,0 |
| silme | **%50,0** | %8,3 | %37,5 |
| tam_engelleme | %96,7 | **%100,0** | %96,7 |
| tek_hizmete_izin | **%17,5** | %10,0 | %12,5 |
| **Toplam** | %65,5 | **%68,5** | %63,5 |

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
   yönergenin yerine v3'te olumlu bir yönerge ("kuralı olduğu gibi kopyala") denendi; `silme`
   kalıbı %8,3'ten %37,5'e çıktı, yani düzelme oldu — ama v1'in %50'sine ulaşamadı ve aynı
   değişiklik başka kalıpları bozdu.

### Yöntem üzerine uyarı

v2 ve sonraki sürümler, **aynı 200 cümlede ölçülen** başarısızlıklara bakılarak yazıldı. Ayrı bir
sınama kümesi tutulmadığı için bu oranlar iyimserdir: istem, üzerinde ölçüldüğü kümeye uydurulmuş
olabilir. Yansız bir tahmin için vakaların bir bölümü ayrılıp istem yazımında hiç kullanılmamalıdır.
Bu sınırlama raporda açıkça belirtilmelidir; gizlenirse sayı olduğundan iyi görünür.

Kullanılacak istem olarak v2 seçildi, çünkü ölçülen en iyi sonucu o verdi. Ama bu seçimin kendisi de
aynı 200 cümleye bakılarak yapıldı; yansız bir doğruluk tahmini **değildir**. Raporda verilecek sayı
"bu istem bu küme üzerinde %68,5 doğruluk gösterdi" biçiminde, kümenin istem yazımında kullanıldığı
belirtilerek yazılmalıdır.

### Hangi kalıplar hâlâ zayıf

En iyi istemde (v2) bile iki kalıp düşük kalıyor ve bunlar raporda açıkça yazılmalıdır:

- **`tek_hizmete_izin` %10** (40 cümle, en kalabalık kalıp). Model izin kuralını doğru yazıyor ama
  izin ve ret kurallarının öncelik sırasını ters veriyor; o durumda izin kuralı hiç değerlendirilmez
  ve hizmet de engellenmiş olur. Ağ açısından sonuç, istenenden daha kısıtlayıcı bir politikadır.
- **`silme` %8,3**. Model, silinecek kuralı aynen döndürmek yerine yeni bir izin kuralı yazıyor.
  Burada bir **tasarım boşluğu** da vardır: ara temsilde bir kuralın eklenmek mi yoksa silinmek mi
  istendiğini belirten alan yoktur (`durum` ve `kurallar` dışında alan yok). Model "bu kuralı sil"
  diyemiyor, yalnızca kural listeliyor. SRS FR-14 silme niyetlerinde eşleşen aktif kuralların
  belirlenmesini istiyor; şema bunu ifade edecek bir alan taşımalıdır. Bu, Emir ve danışmanla
  konuşulması gereken bir SRS/SDD konusudur.

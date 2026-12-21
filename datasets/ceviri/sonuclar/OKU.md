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
| `qwen2.5-7b-instruct-istem-v4` | qwen2.5:7b-instruct (yerel Ollama 0.40.22) | v4 + şemada `islem` alanı | **%73,5** (147/200) | 17.12.2026 |
| `qwen2.5-7b-instruct-istem-v4-tekrar` | aynı model, aynı istem (v4), deney ekranından | v4 | **%74,0** (148/200) | 20.12.2026 |
| `llama3.1-8b-istem-v4` | llama3.1:8b (yerel Ollama 0.40.22) | v4 | **%70,0** (140/200) | 20.12.2026 |
| `qwen2.5-7b-instruct-istem-v5` | qwen2.5:7b-instruct | v5: çelişen çeviri nedeniyle geri gönderilir | **%75,5** (151/200) | 20.12.2026 |
| `qwen2.5-7b-instruct-istem-v6` | qwen2.5:7b-instruct | v6: nedeni ve somut düzeltmeyle | **%84,0** (168/200) | 20.12.2026 |
| `llama3.1-8b-istem-v6` | llama3.1:8b | v6 | **%85,0** (170/200) | 20.12.2026 |
| `qwen2.5-7b-instruct-istem-v7` | qwen2.5:7b-instruct | v7: etkisiz izin tarifle geri gönderilir | **%84,0** (168/200) | 20.12.2026 |
| `llama3.1-8b-istem-v7` | llama3.1:8b | v7 | **%87,0** (174/200) | 20.12.2026 |
| `qwen2.5-7b-instruct-istem-v8` | qwen2.5:7b-instruct | v8: eklenecek ret kuralı hazır JSON | **%89,0** (178/200) | 21.12.2026 |
| `llama3.1-8b-istem-v8` | llama3.1:8b | v8 | **%86,5** (173/200) | 21.12.2026 |

Kullanılan istem sürümü **v8**'dir (21.12.2026'dan önce v6, 20.12.2026'dan önce v4, 17.12.2026'dan önce v2). v4 yalnızca bir
istem değişikliği değildir; ara temsile silme alanı eklenmesiyle birlikte gelir (aşağıdaki "v4"
bölümü). v5 ve v6'nın sistem iletisi v4 ile aynıdır; fark yeniden deneme geri bildirimindedir
(aşağıdaki "v5 ve v6" bölümü). v7 ve v8 de yalnızca geri bildirimi değiştirir (aşağıdaki "v7" ve "v8" bölümleri).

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

## v4: ara temsile silme alanı (17.12.2026)

v2'nin en zayıf iki kalıbından biri olan `silme` (%8,3) için aşağıda "tasarım boşluğu" olarak
yazılan sorun giderildi: ara temsilin her kuralına isteğe bağlı `"islem": "ekle" | "sil"` alanı
eklendi. Doğrulayıcı silme isteğinin ağdaki karşılığını bulur, bulamazsa modeli yeniden dener
(SRS FR-10, FR-14). İstemin 7. maddesi buna göre yeniden yazıldı: v2'deki olumsuz yönerge ("yeni
bir izin kuralı YAZMA") çıkarıldı, yerine olumlu bir yönerge ve tek bir örnek kondu. Diğer maddelere
dokunulmadı. Veri kümesinde değişen tek şey, 12 silme vakasının beklenen çıktısına `"islem": "sil"`
eklenmesidir (`tools/generate_expected.py`, aynı tohum).

**Bu karşılaştırma yalnızca istemin değil, şema + istem değişikliğinin etkisidir.** v2'nin şemasında
silmeyi ifade etmek mümkün değildi.

| Kalıp | v2 | v4 | Değişim |
|---|---:|---:|---|
| belirsiz_niyet | %87,5 | %81,3 | −6,2 (1 cümle, hata payı içinde) |
| bilinmeyen_ad | %93,8 | %87,5 | −6,3 (1 cümle, hata payı içinde) |
| herkese_hizmet_engelleme | %100,0 | %93,8 | −6,2 (1 cümle) |
| hizmet_engelleme | %100,0 | %96,7 | −3,3 (1 cümle) |
| icmp_engelleme | %93,8 | %100,0 | +6,2 |
| iki_yonlu_engelleme | %91,7 | %100,0 | +8,3 |
| **silme** | %8,3 | **%66,7** | **+58,4** |
| tam_engelleme | %100,0 | %100,0 | 0 |
| tek_hizmete_izin | %10,0 | %5,0 | −5,0 (2 cümle, hata payı içinde) |
| **Toplam** | %68,5 | **%73,5** | **+5,0 (10 cümle)** |
| Sağlayıcı hatası | 0 | 0 | |
| İlk denemede çözülen | 198/200 | 194/200 | |
| Ortanca gecikme | ~2600 ms | 2928 ms | |

Toplamdaki 10 cümlelik artış hata payının (±3 cümle) üç katından fazladır; **gerçektir**. Artışın
neredeyse tamamı `silme` kalıbından gelir (2 → 16 doğru). Diğer kalıplardaki değişimler 1–2 cümledir
ve gürültü sınırındadır; v2→v3'te görülen türden yerel olmayan bir bozulma bu kez ölçülmedi.

**Silmede gündelik ve teknik cümle farkı.** Her vakanın iki cümlesinden biri gündelik (#1), biri
teknik (#2) yazdırılmıştı:

| Silme cümleleri | v2 | v4 |
|---|---:|---:|
| Teknik (#2) | 1/12 | **12/12** |
| Gündelik (#1) | 1/12 | 4/12 |

Teknik bir silme isteğini model artık hatasız anlıyor. Kalan 8 hatanın hepsi gündeliktir ve 6'sı
aynı biçimdedir: *"Guests should be able to ping the mail server again."* gibi cümlelerde model
engeli kaldırmak yerine **yeni bir izin kuralı** yazıyor (2'sinde hem izin yazıp hem silme istiyor).
Kalan 2'si kural yerine soru soruyor. Ağ açısından izin kuralı yazmak da trafiği açar, ama ret kuralı
ağda kalır ve kural kümesi gereksiz büyür; bu yüzden yanlış sayılır.

**Gerçek ağda doğrulama (17.12.2026).** Ryu + Mininet açıkken deneme aracıyla iki cümle art arda
çevrildi: *"Guests must not be able to ping the web server."* ağa `0000000000000001/2` olarak yazıldı;
ardından *"Remove the rule that blocks ping from guest_net to web_server."* için model
`"islem": "sil"` döndürdü, doğrulayıcı kuralı ağda buldu (model önceliği 1100 diye yanlış kopyalasa
da içerik tek bir kurala uyduğu için), kural silindi. Denetleyiciye doğrudan sorulduğunda yalnızca
varsayılan politika kuralı kalmıştı.

Aynı yöntem uyarısı v4 için de geçerlidir: 7. madde v2'nin bu kümedeki silme hatalarına bakılarak
yeniden yazıldı. %73,5 de yansız bir tahmin değildir.

### Hangi kalıplar hâlâ zayıf

v2'de iki kalıp düşük kalıyordu ve bunlar raporda açıkça yazılmalıdır. v4'te `silme` büyük ölçüde
düzeldi (bkz. yukarıdaki bölüm); `tek_hizmete_izin` hâlâ en zayıf kalıptır (%5,0):

- **`tek_hizmete_izin` %10** (40 cümle, en kalabalık kalıp). Model izin kuralını doğru yazıyor ama
  izin ve ret kurallarının öncelik sırasını ters veriyor; o durumda izin kuralı hiç değerlendirilmez
  ve hizmet de engellenmiş olur. Ağ açısından sonuç, istenenden daha kısıtlayıcı bir politikadır.
- **`silme` %8,3**. Model, silinecek kuralı aynen döndürmek yerine yeni bir izin kuralı yazıyor.
  Burada bir **tasarım boşluğu** da vardır: ara temsilde bir kuralın eklenmek mi yoksa silinmek mi
  istendiğini belirten alan yoktur (`durum` ve `kurallar` dışında alan yok). Model "bu kuralı sil"
  diyemiyor, yalnızca kural listeliyor. SRS FR-14 silme niyetlerinde eşleşen aktif kuralların
  belirlenmesini istiyor; şema bunu ifade edecek bir alan taşımalıdır. **17.12.2026: giderildi**
  (`islem` alanı, v4). SRS FR-14 ve SDD Ek A bu alana göre güncellenmelidir.

## İkinci model; v5 ve v6: kendi içinde çelişen çeviri (20.12.2026)

Bu bölümdeki koşular Deneyler ekranındaki deney hizmetiyle (YB-16) yapıldı: aynı makine, aynı 200
cümle, sıcaklık 0, en fazla iki yeniden deneme, sağlayıcı hatası her koşuda 0.

### v4'ün yeniden ölçümü ve ikinci model

qwen2.5:7b-instruct v4 ile bugün %74,0 verdi (17.12.2026: %73,5): fark 1 cümle, hata payı içinde.
llama3.1:8b aynı istemle %70,0 verdi; 8 cümlelik fark hata payının üstündedir, v4'te qwen daha iyidir.

İki modelin en büyük hatası aynıdır: `tek_hizmete_izin` ikisinde de **2/40**. Model izin ve ret
kurallarını doğru yazıyor ama ret kuralına daha büyük öncelik veriyor (ör. izin 1000, ret 1010);
büyük öncelik önce değerlendirildiği için izin hiç çalışmaz. İstemin 4. maddesi bunu açıkça
söylediği hâlde oluyor; iki farklı modelde aynı oranda olması, sorunun tek bir modelin tuhaflığı
olmadığını gösterir. Bu çıktıyı çatışma denetleyicisi gölgeleme olarak yakalar ve onayı engeller,
yani kural ağa gitmez; ama uzman her seferinde düzeltme istemek zorunda kalır.

### v5: neden geri bildirimi

Çevirinin kendi ekleme kuralları arasında gölgeleme ya da aynı öncelikte doğrudan çelişki varsa,
kurallardan biri hiçbir zaman uygulanmaz ya da hangisinin uygulanacağı belirsizdir. Kullanıcı ne
istemiş olursa olsun bu bir çeviri hatasıdır. v5'te böyle bir yanıt, deneme hakkı varsa, nedeniyle
modele geri gönderildi (`validation/SelfConsistency`): "2. kural (ret, öncelik 1010) 1. kuralı (izin,
öncelik 1000) tamamen kapsıyor … 1. kural hiçbir zaman uygulanmaz."

Sonuç: %75,5, yani +3 cümle (hata payı içinde); `tek_hizmete_izin` 5/40. Deneme kayıtlarına
bakıldığında qwen geri bildirimi alıyor ama **üç denemede de birebir aynı yanıtı veriyor**. Token
%24 arttı. Soyut bir açıklama 7B modelde davranışı değiştirmedi.

### v6: somut düzeltme

v6'da aynı geri bildirim, yapılacak düzeltmeyi sayısıyla söyler: "1. kuralın "oncelik" değerini 1110
yap. Başka hiçbir alanı değiştirme ve hiçbir kuralı çıkarma." (Kapsanan dar kural, kapsayan kuralın
100 üstüne alınır; biri ötekini kapsamıyorsa yalnızca farklı öncelik verilmesi istenir.)

| Kalıp | qwen v4 | qwen v5 | qwen v6 | llama v4 | llama v6 |
|---|---:|---:|---:|---:|---:|
| belirsiz_niyet | 13/16 | 13/16 | 13/16 | 13/16 | 13/16 |
| bilinmeyen_ad | 14/16 | 14/16 | 14/16 | 14/16 | 14/16 |
| herkese_hizmet_engelleme | 16/16 | 16/16 | 16/16 | 15/16 | 15/16 |
| hizmet_engelleme | 29/30 | 29/30 | 29/30 | 28/30 | 28/30 |
| icmp_engelleme | 16/16 | 16/16 | 16/16 | 16/16 | 16/16 |
| iki_yonlu_engelleme | 12/12 | 12/12 | 12/12 | 9/12 | 9/12 |
| silme | 16/24 | 16/24 | 16/24 | 14/24 | 14/24 |
| tam_engelleme | 30/30 | 30/30 | 30/30 | 29/30 | 29/30 |
| **tek_hizmete_izin** | **2/40** | **5/40** | **22/40** | **2/40** | **32/40** |
| **Toplam** | **%74,0** | **%75,5** | **%84,0** | **%70,0** | **%85,0** |

Üç gözlem:

1. **Kazanç yerel ve kayıpsız.** v4'ten v6'ya qwen 20, llama 30 cümle kazandı; iki modelde de
   önceden doğru olan **hiçbir** cümle yanlışa dönmedi ve öteki kalıplar hiç oynamadı. v2→v3'te
   görülen türden yerel olmayan bozulma yoktur; çünkü değişiklik sistem iletisine değil, yalnızca
   çelişen yanıtın yeniden istenmesine dokunur.
2. **Küçük modele neden değil, ne yapılacağı söylenmeli.** v5 ile v6 arasındaki tek fark düzeltme
   cümlesidir; +3 cümleden +20 cümleye çıkış bu cümleden gelir.
3. **Model karşılaştırması sürüme bağlıdır.** v4'te qwen 8 cümle öndeydi; v6'da llama 2 cümle önde,
   yani ölçüm duyarlığında eşitler. llama silmede ve iki yönlü engellemede zayıf, geri bildirime
   daha iyi uyuyor (tek hizmete izinde 32/40). İki model 153 cümlede birlikte doğru, 15 cümlede
   birlikte yanlış; kalan 32 cümlede yalnızca biri doğru.

Bedeli: yeniden istenen cümle qwen'de 7'den 32'ye, llama'da 5'ten 42'ye çıktı; token %15 (qwen) ve
%22 (llama) arttı, ortanca gecikme 3,5–4 sn civarında kaldı.

**Kural neden kendiliğinden düzeltilmiyor?** Öncelikleri programın değiştirmesi daha ucuz olurdu.
Ama dar kuralı öne almak bir izni etkinleştirir, yani ağda erişim açar. Model o izin kuralını yanlış
yazmışsa otomatik düzeltme hatayı güvenlik açığına çevirir. Bu yüzden karar modelin yeni yanıtına,
hak kalmadıysa çatışma denetleyicisine ve uzmana bırakılır.

**Yöntem uyarısı burada da geçerlidir.** Denetimin kendisi iki kuralın anlamından çıkar, kümeye özgü
metin içermez; ama eklenme kararı yine bu kümedeki hatalara bakılarak verildi. %84,0 ve %85,0 yansız
tahminler değildir.

### Kalan zayıflık

`tek_hizmete_izin` hâlâ en zayıf kalıptır. Kalan hataların çoğu artık başka türdendir: model
**yalnızca izin kuralını yazıyor**, "geri kalanı engelle" kuralını hiç yazmıyor (qwen 11, llama 4
cümle). Ağın varsayılanı izin olduğu için bu kural hiçbir şeyi değiştirmez. Aynı yolla ("bu kural
etkisiz; istek bir kısıtlama içeriyorsa onu da yaz") denetlenip geri gönderilebilir. Bu, v7'de
yapıldı (aşağıda).

## v7: etkisiz izin kuralının geri gönderilmesi (20.12.2026)

v7, kesişen hiçbir ret kuralı olmayan (ne aynı yanıtta ne ağda) izin kuralını "hiçbir trafiği
değiştirmiyor" diye modele geri gönderir. Geri bildirim, tarif olarak şunu söyler: istek erişimi bir
hizmetle **sınırlıyorsa** aynı kaynak ve hedef için `any`/`any` bir ret kuralı da yaz, izin kuralının
önceliği ondan büyük olsun; istek bir sınırlama içermiyorsa durum `belirsiz` döndür. Ağdaki bir ret
kuralını delen izin (bilinçli istisna) etkilidir ve geri gönderilmez.

| Kalıp | qwen v6 | qwen v7 | llama v6 | llama v7 |
|---|---:|---:|---:|---:|
| tek_hizmete_izin | 22/40 | 22/40 | 32/40 | **36/40** |
| silme | 16/24 | 16/24 | 14/24 | 14/24 |
| öteki yedi kalıp | aynı | aynı | aynı | aynı |
| **Toplam** | **%84,0** | **%84,0** | **%85,0** | **%87,0** |

- **llama** 4 cümle kazandı, hiç cümle kaybetmedi. Kazanılan 4 cümlenin hepsi tek hizmete izin kalıbında.
  Çevrilemeyen 3 cümle (`CEVIRILEMEDI`: üç denemede de şema hatası) v6'da da yanlıştı.
- **qwen** cümle cümle v6'nın aynısını verdi (kazanılan 0, kaybedilen 0). Denetim çalışıyor: 11 cümlede
  geri bildirim gönderildi. Ama qwen üç denemede de aynı tek izin kuralını döndürdü. Bu, sıra
  sorununda v5'te görülenin aynısıdır: nedeni ve tarifi anlatan geri bildirimi küçük model yok sayıyor.
- Ortanca gecikme llama v7'de 7,5 sn ölçüldü (v6'da 4,0 sn). Bu artışın sebebi istem değil: koşu
  sırasında aynı makinede kod derlemesi ve ikinci bir kod inceleme aracı çalışıyordu. Token artışı
  (%6, llama; %12, qwen) istemden gelir. qwen v7'nin gecikmesi 4,2 sn'dir.

Bundan çıkan ders v6'dakinin aynısıdır: küçük modele ne yapacağı **somut** olarak söylenmeli. v8 bu
yüzden eklenecek ret kuralını hazır JSON olarak verir.

## v8: eklenecek kuralın hazır verilmesi (21.12.2026)

v8'de etkisiz izin için geri bildirim, eklenecek ret kuralını tam olarak yazar: "1. kuralı aynen bırak,
kurallar listesine şu ret kuralını EKLE: {"oncelik":990,"eylem":"ret","kaynak":...,"protokol":"any",
"hedef_port":"any",...}". Ret, izin kuralının 10 altına konur (en az 2); izin bu kadar aşağıdaysa
izin kuralının yeni önceliği de sayıyla söylenir. Koşu son koddan derlenen jar'la, makinede başka
ağır iş yokken yapıldı.

| Kalıp | qwen v6 | qwen v7 | qwen v8 | llama v6 | llama v7 | llama v8 |
|---|---:|---:|---:|---:|---:|---:|
| tek_hizmete_izin | 22/40 | 22/40 | **32/40** | 32/40 | 36/40 | 35/40 |
| silme | 16/24 | 16/24 | 16/24 | 14/24 | 14/24 | 14/24 |
| öteki yedi kalıp | aynı | aynı | aynı | aynı | aynı | aynı |
| **Toplam** | %84,0 | %84,0 | **%89,0** | %85,0 | %87,0 | %86,5 |
| Yeniden istenen cümle | 32 | 45 | 45 | 42 | 50 | 50 |
| Ortanca gecikme | 3541 ms | 4239 ms | 4559 ms | 4014 ms | 7488 ms* | 3952 ms |
| Token | 466 835 | 523 309 | 498 409 | 443 669 | 470 841 | 473 351 |

\* Makinede derleme ve kod incelemesi aynı anda çalışıyordu (v7 bölümü).

- **qwen** v6'ya göre 10 cümle kazandı, hiçbirini kaybetmedi; kazanılanların hepsi tek hizmete izin
  kalıbında. v7'nin tarifini yok sayan model, hazır kuralı kopyalıyor.
- **llama** v7'ye göre 1 cümle kaybetti (hata payı içinde, ±3 cümle). Kaybedilen cümlede
  (`T2-013#2`) model ilk denemede sıra hatası yaptı; düzeltmede ret kuralını çıkardı; v8'in verdiği
  ret kuralını üçüncü denemede ekledi ama bu kez izin kuralının protokolünü de `any` yaptı ve yanıt
  şemadan geçmedi. Yani llama hazır kuralı alıyor ama yanındaki kuralı bozabiliyor.
- İki model artık %86,5–89,0 aralığında; fark hata payının biraz üstünde ve sürüme göre yön
  değiştirdiği için "qwen daha iyi" denemez.
- **Yöntem uyarısı aynen geçerlidir.** %89,0 ve %86,5 yansız tahmin değildir (yukarıda).

### Kalan hatalar

`tek_hizmete_izin` hâlâ en zayıf kalıp (qwen 8, llama 5 hata). qwen'de kalan hatalar çoğunlukla
yanlış kural (öncelik ya da hizmet), llama'da üç deneme sonunda şemadan geçmeyen yanıt. `silme`
(qwen 16/24, llama 14/24) hiçbir sürümde değişmedi; bu kalıbın hataları ağdaki kuralı bulamamaktan
gelir ve geri bildirimle düzelmiyor.

## v9: modele verilmemiş bilgiye atıf (21.12.2026)

Birinci sınama kümesi, "son incelemede işaretlenen makineler" gibi isteklerde modelin soru sormak yerine
envanterden bir ad seçtiğini gösterdi. v9 sistem iletisine madde 9'u ekler: önceki konuşma, e-posta, liste,
"şu/o" gibi modele verilmemiş bir şeye atıf yapan istek belirsizdir; envanterde benzer bir ad olsa bile
seçilmez. Envanter açıklamasına uyan betimlemeler ("misafir Wi-Fi") belirsiz değildir.

Bu kümedeki (geliştirme) sonuç, bir şeyin bozulup bozulmadığını görmek içindir; v9'un etkisi ikinci sınama
kümesinde ölçüldü (`datasets/sinama2/OKU.md`).

| | qwen v8 | qwen v9 | llama v8 | llama v9 |
|---|---:|---:|---:|---:|
| 200 cümle | %89,0 | %87,5 | %86,5 | %89,0 |
| belirsiz_niyet (16) | 13 | 10 | 13 | 16 |
| silme (24) | 16 | 16 | 14 | 16 |
| v8'e göre düzeltilen / bozulan cümle | | 5 / 8 (p = 0,58) | | 10 / 5 (p = 0,30) |

İki modelde de fark gürültü düzeyindedir (McNemar kesin sınaması). Dikkat çeken tek şey qwen'in bu kümedeki
belirsiz isteklerde 13'ten 10'a düşmesidir: "dosya sunucusuna erişimi kısıtla" gibi dış atıf içermeyen genel
isteklerde v9 ile kural yazdı. Yeni madde, eski madde 8'in genel belirsizlik örneklerinin etkisini zayıflatmış
olabilir; ikinci sınama kümesinde de kendi içinde eksik isteklerde v9 bir şey kazandırmadı.

## İstem v10 ve v11 adayı (21.12.2026)

v10 silmeyi yeniden tasarladı: model silinecek kuralı tarif eder, eşleştirmeyi doğrulayıcı yapar.

| | qwen v9 | qwen v10 | llama v9 | llama v10 | llama v11 adayı |
|---|---:|---:|---:|---:|---:|
| 200 cümle | %87,5 | %89,5 | %89,0 | %81,0 | %81,0 |
| silme (24) | 16 | 21 | 16 | 21 | 21 |
| tek_hizmete_izin (40) | 34 | 31 | 33 | 16 | 16 |
| v9'a göre düzeltilen / bozulan | | 11 / 7 (p = 0,48) | | 6 / 22 (p = 0,004) | |

llama'da "yalnızca X'e izin ver" cümleleri v10 ile bozuldu: izin kuralına daha düşük öncelik veriyor ve
doğrulayıcının somut düzeltmesine rağmen üç denemede düzeltemiyor. v11 adayı (silme maddesini yalnızca
silmeye sınırlayan bir cümle) hiçbir şey değiştirmedi ve elendi. v10 geçerli istemdir; gerekçe ve
bağımsız ölçüm `docs/test-kanitlari.md`, "Silmenin yeniden tasarımı ve istem v10".

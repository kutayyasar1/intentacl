# IntentACL üçüncü bağımsız sınama kümesi — kural silme

OpenAI GPT via Codex bu kümeyi 2026-12-21 tarihinde, silme mantığı yeniden tasarlanmadan önce hazırladı. Amaç, sistemin benzer aktif kurallar arasından doğru olanları seçip seçmediğini ve hangi kuralı sileceği belli olmadığında açıklama isteyip istemediğini ölçmektir.

**Bu küme yalnızca bağımsız değerlendirme içindir. Cümleler, beklenen yanıtlar ve sonuçlar istem, model veya silme mantığı ayarında hiç kullanılmadı ve asla kullanılmamalıdır.**

20 vakanın her birinde gündelik İngilizce, resmî veya ayrıntılı İngilizce ve Türkçe sırasıyla üç istek vardır. Her isteği aynı başlangıç listesiyle ayrı ayrı değerlendirin. Bir silme işlemi sonraki isteğin listesini değiştirmez.

| Kalıp | Vaka | Beklenen yanıt |
|---|---:|---|
| `silme_tek` | 10 | Aynı yöndeki en az üç kuraldan birini sil |
| `silme_cift` | 3 | Açıkça istenen iki kuralı da sil |
| `silme_yok` | 4 | Aranan kural yok, `belirsiz` döndür |
| `silme_belirsiz` | 3 | Tek kural isteniyor ama birden fazla aday var, `belirsiz` döndür |

Depo kökünde `python datasets/sinama3-silme/kontrol.py --incele` komutu modeli çalıştırmadan verileri denetler ve 60 isteği kurallarla birlikte yazdırır.

Denetim doğal dili çözümlemez. `REQUESTS` tablosuna cümlelerden elle aktarılan kaynak ve hedefi yönüyle birlikte arar. B-01’de yalnızca bu ikisi, B-02’de ayrıca izin eylemi, B-03’te ise ret eylemi ve TCP koşulu aranır. Her birinde en az iki aday kalmalıdır. Y vakalarında eylem, protokol ve hizmet de belirtilir ve hiçbir satır eşleşmemelidir. Önceki üç kümeyle karşılaştırmada aktif kurallar ve beklenen işlemler birlikte ele alınır. Satır sırası, gerekçe ve soru metni dikkate alınmaz.

## İnceleme ve dondurma

Küme, Codex'e istem dosyası silinmiş ve silme mantığının yeni hâli bulunmayan bir depo kopyasında yazdırıldı. 60 cümle model çalıştırılmadan elle tek tek okundu. Her cümlenin beklenen yanıtı tek anlamlı bulundu ve hiçbir cümle değiştirilmedi. `kontrol.py` geçti. Küme bu durumuyla, hiçbir model ölçümü yapılmadan dondurulmuştur.

Ölçüm planı:

- Eski yapı (istem v9, model silinecek kuralı listeden kopyalar) ile yeni yapı (istem v10, model kuralı tarif eder, eşleştirmeyi ve soruyu doğrulayıcı yapar) aynı iki modelle bu kümede karşılaştırılacak.
- `silme_yok` ve `silme_belirsiz` vakalarında doğru yanıt kullanıcıya soru sorulmasıdır. Sorunun modelden mi doğrulayıcıdan mı geldiği puanı değiştirmez.

## Sonuç (21.12.2026)

Aynı 60 cümle, aynı iki model, sıcaklık 0. Eski yapı istem v9'dur: model silinecek kuralı aktif kurallar
listesinden bütün alanlarıyla kopyalar; eşleşme yoksa model yeniden denenir. Yeni yapı istem v10'dur:
model kuralı tarif eder, eşleştirmeyi doğrulayıcı yapar; eşleşme yoksa ya da birden çok kural uyuyorsa
kullanıcıya adayları listeleyen bir soru sorulur.

| | qwen v9 | qwen v10 | llama v9 | llama v10 |
|---|---:|---:|---:|---:|
| **Toplam (60)** | %38,3 | **%71,7** | %23,3 | **%86,7** |
| %95 güven aralığı (Wilson) | 27–51 | 59–82 | 14–35 | 76–93 |
| `silme_tek` (30) | 6 | 21 | 8 | 28 |
| `silme_cift` (9) | 4 | 7 | 4 | 5 |
| `silme_yok` (12) | 8 | 11 | 1 | 12 |
| `silme_belirsiz` (9) | 5 | 4 | 1 | 7 |
| Düzelen / bozulan cümle | | 24 / 4 | | 40 / 2 |
| McNemar kesin sınaması | | p = 0,0002 | | p < 0,0001 |
| Cümle başına ortalama deneme | 1,68 | 1,00 | 1,98 | 1,00 |
| Ortanca süre | 4,0 sn | 2,5 sn | 8,1 sn | 1,9 sn |

v9'da llama'nın 21 cümlesi **hiç çevrilemedi**: model kopyaladığı kuralı her denemede biraz farklı yazdı,
doğrulayıcı her seferinde "ağda yok" dedi ve denemeler bitti. v10'da bu hata türü yok.

**v10'da kalan hatalar ve ne kadar tehlikeli oldukları:**

| Hata türü | qwen | llama | Sonuç |
|---|---:|---:|---|
| Eylemi ya da hizmeti yanlış tarif etti, doğrulayıcı uyan kural bulamadı ve sordu | 5 | 0 | Güvenli: kullanıcı aday listesinden seçer |
| Tarifi eksik bıraktı, birden çok kural uydu ve sordu (beklenen tek ya da çift silmeydi) | 0 | 4 | Güvenli |
| Silme yerine izin kuralı yazdı ("lift the block", "undo") ya da silmenin yanına kural ekledi | 5 | 0 | Uzman onayında görülür: kümede "ekleme" satırı çıkar |
| İki kuralın yalnızca birini sildi | 0 | 2 | Eksik iş; ağda fazladan kural kalır |
| Belirsiz istekte tek adayı seçti ya da hepsini sildi (`silme_belirsiz`) | 5 | 2 | **Riskli**: model port ya da hizmet uydurdu, doğrulayıcı tek kural buldu |
| Eylemi ters okuyup başka bir kuralı sildi (Y-03 #1: "lets lab_net use MySQL" için ret kuralı) | 1 | 0 | **Riskli**: engel kaldırılır. Etki özeti "Engel kaldırılır" diye gösterir |
| Fazladan bir kural daha sildi (T-06 #1) | 1 | 0 | **Riskli**, uzman onayında görülür |

Yorum: silmede kopyalama yerine tarif işe yaradı, iki modelde de fark anlamlı. Kalan riskli hataların
ortak noktası, modelin kullanıcının söylemediği bir ayrıntıyı (port, eylem) yazmasıdır. Doğrulayıcı
yazılan her ayrıntıyı doğru kabul ettiği için bunu yakalayamaz; uzman onayı ve etki özeti son güvencedir.

Raporlar `sonuclar/` altında. İstem v10 bu kümenin sonuçlarına bakılarak **değiştirilmedi**; küme v10
yazıldıktan sonra, ölçümden önce donduruldu (commit `31e2832`).

### Karşılaştırma: v9 istemi + yeni eşleştirici

Kazancı eşleştirici mi, yeni istem mi sağlıyor? v9 istemi yeni doğrulayıcıyla birlikte de ölçüldü:
qwen %40,0, llama %41,7 (v10: %71,7 ve %86,7). v9 istemi modelden bütün alanları yazmasını istiyor; model
bilmediği önceliği ya da portu uyduruyor, eşleştirici de yazılan her alanın tutmasını beklediği için "uyan
kural yok" diye soruyor (qwen'de 17, llama'da 13 cümle). Kazancı sağlayan, "bilmediğini yazma" talimatı.
Raporlar: `sonuclar/*-istem-v9-eslestirici.*`.

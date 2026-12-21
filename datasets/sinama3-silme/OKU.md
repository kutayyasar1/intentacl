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

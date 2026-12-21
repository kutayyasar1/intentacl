# IntentACL dördüncü bağımsız sınama kümesi

Bu küme, gündelik İngilizce, ayrıntılı İngilizce ve Türkçe ağ erişimi isteklerinin doğru ACL kurallarına çevrilip çevrilmediğini ölçer. Ayrıca benzer aktif kurallar arasından doğru silme hedefinin seçilmesini ve bilgi yetersizken açıklama istenmesini sınar. Vakalar elle seçildi. `tohum` hazırlama tarihini gösterir.

**Bu küme istem ayarı için asla kullanılmamalıdır. Cümleleri, beklenen çıktıları veya ölçüm sonuçlarını istemi değiştirmek için kullanmayın.**

## Dağılım

| Kalıp | Vaka | Cümle |
|---|---:|---:|
| `tam_engelleme` | 3 | 9 |
| `hizmet_engelleme` | 5 | 15 |
| `herkese_hizmet_engelleme` | 3 | 9 |
| `icmp_engelleme` | 3 | 9 |
| `iki_yonlu_engelleme` | 4 | 12 |
| `tek_hizmete_izin` | 8 | 24 |
| `silme` | 6 | 18 |
| `belirsiz_niyet` | 5 | 15 |
| `bilinmeyen_ad` | 3 | 9 |
| **Toplam** | **40** | **120** |

Her vakanın üç cümlesi de aynı yanıtı gerektirir. **#1** gündelik İngilizce, **#2** daha resmî veya ayrıntılı İngilizce, **#3** doğal Türkçedir. Her cümleye vakanın özgün aktif kural listesiyle başlayın. Bir silme işlemini sonraki cümleye taşımayın. Yalnızca silme vakalarında aktif kurallar bulunur. H4-S1-06 iki kuralın birlikte silinmesini ister.

## Denetim

Depo kökünde `python datasets/sinama4/kontrol.py` çalıştırın. Her vakayı kuralları ve üç cümlesiyle görmek için `--incele` ekleyin. İki komut da modeli çalıştırmaz.

Denetleyici envanteri bayt düzeyinde karşılaştırır, şemayı, korunan akışları, gölgelenmeyi ve silme hedeflerini denetler. Geliştirme kümesiyle ilk üç sınamadaki cümleleri ve kalıp, kaynak, hedef, protokol, hedef port birleşimlerini karşılaştırır. Çift yönlü kuralların her yönü ve hizmet istisnalarının genel ret kuralı da karşılaştırmaya girer. Silme alt türleri aynı kalıp sayılır. Kurala dönüşmeyen isteklerde ve doğal dildeki cihaz tariflerinde anlam denetimi için dökümü okuyun.

## Puanlama

`ceviri.veri.dizini` özelliğini `datasets/sinama4` klasörünün mutlak yoluna ayarlayın. `TranslationCaseFiles` ile envanteri ve vakaları yükleyin. Her cümlenin sonucunu `TranslationScorer.score` ile ayrı değerlendirin.

- Puanlayıcı adresleri ve hizmetleri çözümler. Eylem, yön, protokol, hedef port ve kural sayısı eşleşmelidir. Silmede, vakanın aktif listesindeki hedefin sırası da eşleşmelidir.
- Yalnızca kesişen kuralların göreli önceliği önemlidir. Tek hizmete izin verildiğinde o hizmetin izni aynı yöndeki genel retten önce gelmelidir. Gerekçe ve soru metinleri puanı etkilemez.
- Eksik bilgi ve envanter dışı ad vakalarında doğru sonuç `belirsiz` durumudur. Bu iki grubun sonuçlarını ayrı ayrı raporlayın.
- Cümle doğruluğunu `DOGRU` sayısını 120’ye bölerek hesaplayın. Çevrilemeyen cümleler de paydaya girer. Vaka doğruluğu için üç cümlesi de doğru olan vaka sayısını 40’a bölün. Aynı vakanın üç söylenişi bağımsız örnekler değildir.

## İnceleme ve dondurma (21.12.2026)

Küme, istem v10'un ikinci sınama kümesinde eklemeleri gerilettiği görüldükten sonra, olası bir düzeltmeyi
yansız ölçmek için yazdırıldı. Codex'e verilen çalışma kopyasında istem dosyası, `docs/test-kanitlari.md`
ve bütün sonuç klasörleri yoktu; OKU dosyalarının sonuç bölümleri de silinmişti. 120 cümle model
çalıştırılmadan elle tek tek okundu. Hiçbir cümle değiştirilmedi. `kontrol.py` geçti. Küme bu hâliyle,
hiçbir ölçüm yapılmadan dondurulmuştur.

## Sonuç (21.12.2026)

Küme iki istemle ölçüldü: v10 (geçerli istem) ve v9 + tarifle eşleştiren doğrulayıcı. İstem kararı
geliştirme kümesi ve üçüncü (silme) kümesiyle, bu kümenin sonuçları görülmeden verildi; bu küme yalnızca
raporlandı.

| | qwen v9+eşl. | qwen v10 | llama v9+eşl. | llama v10 |
|---|---:|---:|---:|---:|
| Toplam (120) | %70,0 | %72,5 | %73,3 | %69,2 |
| Silme (18) | 4 | 16 | 6 | 15 |
| Tek hizmete izin (24) | 21 | 15 | 21 | 11 |
| İki yönlü engelleme (12) | 9 | 8 | 8 | 4 |
| Belirsiz niyet (15) | 2 | 1 | 5 | 5 |
| Bilinmeyen ad (9) | 8 | 8 | 9 | 9 |

İki istem arasındaki toplam fark anlamlı değil (McNemar p = 0,70 ve 0,47). v10 silmeyi düzeltiyor, tek
hizmete izni bozuyor. Belirsiz niyet (soru sorması gereken istekler) iki istemde de en zayıf kalıp.
Ayrıntı: `docs/test-kanitlari.md`, "Silmenin yeniden tasarımı ve istem v10". Bu küme de artık
görülmüştür.

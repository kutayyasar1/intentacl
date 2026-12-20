# IntentACL çeviri sınama kümesi

OpenAI GPT via Codex bu bağımsız kümeyi 2026-12-21 tarihinde hazırladı. Her vakanın ilk iki cümlesi İngilizce, üçüncü cümlesi Türkçedir. Toplam 40 vaka ve 120 cümle vardır. Her vaka kendi aktif kurallarıyla ayrı değerlendirilir.

**Bu küme istem ayarında hiç kullanılmadı. İstemi değiştirmek için bu kümenin cümlelerini, beklenen çıktılarını veya ölçüm sonuçlarını asla kullanmayın.** Ölçümden önce model ve istem sürümünü sabitleyin.

| Kalıp | Vaka |
|---|---:|
| tam_engelleme | 6 |
| tek_hizmete_izin | 8 |
| hizmet_engelleme | 6 |
| iki_yonlu_engelleme | 3 |
| herkese_hizmet_engelleme | 3 |
| icmp_engelleme | 3 |
| silme | 5 |
| belirsiz_niyet | 3 |
| bilinmeyen_ad | 3 |

Depo kökünde `python datasets/sinama/kontrol.py` ile verileri denetleyin. Vaka tablosunu ve cümleleri de görmek için `--incele` ekleyin. `tohum` alanındaki 20261221 hazırlama tarihini gösterir. Vakalar rastgele seçilmedi.

## İnceleme (21.12.2026, ölçümden önce)

Bütün beklenen çıktılar ve 120 cümle ekip tarafından tek tek okundu, ardından ikinci bir bağımsız
okuma yapıldı. Bunun sonucunda ölçümden **önce** 22 cümle netleştirildi; beklenen çıktılara dokunulmadı:

- "Ping" diyen cümleler "tüm ICMP" olarak yazıldı. Beklenen kural bütün ICMP'yi engeller, ping ise
  yalnızca bir ICMP türüdür. Sistemin istemi pingi ICMP sayar; ama başlık sayısı bu yaklaşıma dayanmasın.
- Kapsamı tartışmalı ifadeler düzeltildi: "UDP 53" yerine "hedef portu 53", "başka bir şey açık
  kalmasın" yerine "yalnızca ... üzerinden erişilebilsin", eylemsiz cümle yerine açık istek.

Raporlarken dikkat:

- Türkçe cümleler (#3) çoğunlukla İngilizce #2'den daha kısa ve az ayrıntılı. Türkçe ile İngilizce
  arasındaki fark yalnızca dilden kaynaklanmaz; kontrollü bir dil karşılaştırması değildir.
- Cümleler birbirinden bağımsız değildir (aynı vakanın üç söylenişi). Sonuç hem cümle hem vaka
  (üç cümlenin üçü de doğru) düzeyinde verilmeli.
- Son doğruluk yeniden denemelerin yardımını içerir; ilk denemenin doğruluğu ayrıca verilmeli.

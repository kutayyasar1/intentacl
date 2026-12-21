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

## Sonuç (21.12.2026, istem v8, kümenin ilk ve tek ölçümü)

**Not (21.12.2026, sonradan):** Aşağıdaki 3. bulgu istem v9'u doğurdu; bu küme bu yüzden artık "görülmüş"
sayılır ve v9 burada ölçülmedi. v9'un yansız ölçümü ikinci sınama kümesindedir (`datasets/sinama2/`).

Raporlar: `sonuclar/<model>-istem-v8.json` ve `.md`. Parantez içi aralıklar %95 güven aralığıdır (Wilson).

| | qwen2.5:7b-instruct | llama3.1:8b |
|---|---:|---:|
| **Sınama kümesi, 120 cümle** | **%80,0** (96; %72,0–86,2) | **%84,2** (101; %76,6–89,6) |
| Geliştirme kümesi, 200 cümle (karşılaştırma) | %89,0 | %86,5 |
| İngilizce (80 cümle) | %78,8 | %82,5 |
| Türkçe (40 cümle) | %82,5 | %87,5 |
| Vaka düzeyi: üç cümlenin üçü de doğru (40 vaka) | %62,5 (25) | %65,0 (26) |
| Yeniden deneme olmadan doğru | %65,8 (79) | %65,0 (78) |
| Sağlayıcı hatası | 1 | 1 |

| Kalıp | qwen | llama |
|---|---:|---:|
| tam_engelleme | 18/18 | 18/18 |
| hizmet_engelleme | 17/18 | 17/18 |
| herkese_hizmet_engelleme | 8/9 | 8/9 |
| icmp_engelleme | 8/9 | 9/9 |
| iki_yonlu_engelleme | 7/9 | 5/9 |
| tek_hizmete_izin | 18/24 | 22/24 |
| silme | 11/15 | 10/15 |
| bilinmeyen_ad | 9/9 | 9/9 |
| **belirsiz_niyet** | **0/9** | **3/9** |

Okuma:

1. **Geliştirme kümesindeki sayı iyimserdi.** qwen 9 puan düştü (aralığın dışında: %89,0 > %86,2);
   llama'nın 2,3 puanlık düşüşü aralık içinde. İstemin geliştirme kümesine kısmen uydurulduğu beklentisi
   qwen için doğrulandı. Rapora konacak yansız sayılar bunlardır.
2. **Türkçe İngilizceden kötü değil.** İki modelde de Türkçe biraz yüksek; ama Türkçe cümleler daha kısa
   ve aralıklar çakışıyor. Doğru ifade: "Türkçe isteklerde belirgin bir düşüş görülmedi."
3. **En büyük zayıflık belirsiz istekler.** "Son incelemede işaretlenen makineler" gibi bağlam dışı bir
   şeye atıf yapan isteklerde model soru sormak yerine envanterden makul bir ad seçip kural yazıyor
   (ör. kaynak `server_net`). Bu kurallar yine çakışma denetiminden ve uzman onayından geçer, ama uzman
   dikkatli bakmazsa istenmeyen bir kural onaylanabilir.
4. **Bilinmeyen adları çoğunlukla doğrulayıcı yakalıyor, model değil.** 9/9'un modelin kendisinden gelen
   kısmı qwen'de 1, llama'da 0; geri kalanında model envanterde olmayan adı kurala yazdı, doğrulayıcı
   reddetti ve sistem soru döndürdü. Sistem düzeyinde doğru davranış, ama model düzeyinde değil.
5. **İzin kuralının silinmesi yeni bir zayıflık.** Eski kümede silinen hep bir ret kuralıydı; burada
   "HTTPS izin kuralını sil" vakasında qwen üç cümlede de soru sordu, llama yanlış kuralı sildi.
6. Kalan hatalar: kapsamın genişletilmesi (hedef ya da kaynak `any` yapıldı), iki yönlü engellemede tek
   yön, tek hizmete izinde kaynağın ya da sıranın yanlışı.

**Bu bulgular istemi değiştirmek için kullanılmamalıdır** (kümenin kuralı). Belirsiz istekler ya da izin
silme için istem değiştirilirse, değişikliğin etkisi yeni ve görülmemiş bir sınama kümesiyle ölçülmelidir.

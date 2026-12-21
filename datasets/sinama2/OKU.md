# IntentACL ikinci bağımsız sınama kümesi

OpenAI GPT via Codex bu kümeyi 2026-12-21 tarihinde hazırladı. İlk sınamada modelin eksik bilgileri bazen envanterden bir ad seçerek tamamladığı görüldü. Ardından istem değişti. Bu yeni küme, genel çeviri doğruluğunu ve sistemin eksik bilgi olduğunda açıklama isteyip istemediğini ölçmek için hazırlandı.

**Bu küme istem ayarında hiç kullanılmadı. İstemi değiştirmek için bu kümenin cümlelerini, beklenen çıktılarını veya sonuçlarını asla kullanmayın.**

40 vakanın her birinde üç cümle vardır. İlk cümle gündelik İngilizce, ikincisi daha resmî veya ayrıntılı İngilizce, üçüncüsü Türkçedir. Her cümle yalnızca kendi vakasının aktif kurallarıyla değerlendirilir.

| Kalıp | Vaka |
|---|---:|
| tam_engelleme | 3 |
| hizmet_engelleme | 6 |
| herkese_hizmet_engelleme | 3 |
| icmp_engelleme | 3 |
| iki_yonlu_engelleme | 3 |
| tek_hizmete_izin | 8 |
| silme | 5 |
| belirsiz_niyet | 6 |
| bilinmeyen_ad | 3 |

Genel doğruluğu 120 cümle üzerinden hesaplayın. Ayrıca `belirsiz_niyet` için 18 cümlenin kaçında sistemin `belirsiz` döndürdüğünü raporlayın. İlk üç vakada dış bilgiye atıf vardır, son üçünde istek kendi içinde eksiktir. Envanter dışı nesneleri ayrı değerlendirin. Puanlayıcı soru metnini karşılaştırmaz.

Depo kökünde `python datasets/sinama2/kontrol.py` ile verileri denetleyin. Kuralları ve cümleleri birlikte görmek için `--incele` ekleyin. Bu denetim modeli çalıştırmaz.

## İnceleme ve dondurma (21.12.2026)

İstem v9, bu küme yazılmadan **önce** yazıldı; kümeyi yazan Codex'e istem dosyası verilmedi (çalışma kopyasından
silinmişti), yani cümleler isteme göre ayarlanmadı. Küme ölçümden önce iki kez incelendi: beklenen çıktıları
proje ekibi tek tek denetledi, ayrı bir Codex oturumu da 120 cümleyi bağımsız olarak puanladı (118 uygun,
2 tartışmalı, 0 yanlış). Tartışmalı ikisi düzeltildi: H2-T2-02'nin #2 ve #3 cümlelerindeki "uyarı iletileri
için" amacı, SMTP dışındaki trafiğin de engellenip engellenmeyeceğini belirsiz bırakıyordu ve çıkarıldı. Dört
Türkçe cümle (H2-T1-03, H2-T2-04, H2-S1-02, H2-B1-02 #3) anlam değişmeden daha doğal yazıldı. Küme bu hâliyle
commit'lenip donduruldu; sonuçlar aşağıya eklenir.

## Sonuç (21.12.2026, istem v8 ve v9, kümenin ilk ve tek ölçümü)

Raporlar: `sonuclar/<model>-istem-v8|v9.json` ve `.md`. İki istem aynı 120 cümlede, aynı gün ölçüldü.
Parantez içi aralıklar %95 güven aralığıdır (Wilson).

| | qwen v8 | qwen v9 | llama v8 | llama v9 |
|---|---:|---:|---:|---:|
| **120 cümle** | %65,0 (78) | **%68,3** (82; %59,6–76,0) | %72,5 (87) | **%76,7** (92; %68,3–83,3) |
| İngilizce (80) | 54 | 56 | 58 | 63 |
| Türkçe (40) | 24 | 26 | 29 | 29 |
| Üç cümlenin üçü de doğru (40 vaka) | 16 | 21 | 21 | 24 |
| belirsiz_niyet: dış bilgiye atıf (9) | 3 | **6** | 7 | **8** |
| belirsiz_niyet: kendi içinde eksik (9) | 1 | 1 | 2 | 2 |
| bilinmeyen_ad (9) | 7 | 6 | 9 | 9 |
| silme (15) | 4 | 3 | 6 | 6 |
| tek_hizmete_izin (24) | 17 | 18 | 21 | 22 |
| tam / hizmet / herkese / icmp / iki yönlü engelleme (54) | 46 | 48 | 42 | 45 |

**v9 v8'den iyi mi?** Yön olarak evet, iki modelde de; ama fark istatistiksel olarak gösterilemedi. Aynı
cümleler üzerinde eşleştirilmiş karşılaştırma (McNemar kesin sınaması): qwen'de v9 8 cümleyi düzeltti, 4'ünü
bozdu (p = 0,39); llama'da 8 düzeltti, 3 bozdu (p = 0,23). v9'un hedeflediği "dış bilgiye atıf" isteklerinde
artış en belirgin olanıdır (qwen 3 → 6, llama 7 → 8). "Riskli hizmetleri kapat", "SSH politikasını
güncelle", "lab_net'teki bazı bilgisayarlar" gibi kendi içinde eksik isteklerde v9 hiçbir şey değiştirmedi
(iki modelde de 9'da 1–2).

**Bu küme birinci sınama kümesinden zor.** Aynı v8 istemiyle qwen %80,0'dan %65,0'a, llama %84,2'den
%72,5'e düştü. Fark başlıca iki kalıptan geliyor: belirsiz istekler (18 cümle, birinci kümede 9) ve silme.
Silme vakalarında aynı kaynak–hedef çifti için birden çok aktif kural var; model istenen kuralı bulamıyor
("listede yok" diyor), yanlış satırı seçiyor, fazladan kural siliyor ya da silmeyi ekleme sanıyor. Silme
iki modelde ve iki istemde de %20–40'ta kaldı. Yansız doğruluk bu yüzden tek bir sayı değil, kümenin
bileşimine bağlıdır: iki sınama kümesinde %65–84 aralığındadır.

**Doğrulayıcının yakalayamadığı bir hata.** "Ana girişteki güvenlik kamerası" envanterde yok. Model bunu
kurala yazınca doğrulayıcı reddediyor; ama qwen v9 iki cümlede kamera yerine `web_server`'ı ya da `any`'i
hedef yazdı. Bu ad envanterde olduğu için doğrulayıcı geçer; kural ancak çakışma denetiminin bilgi
iletisinde ve uzman onayında yakalanabilir. "LLM'e güvenme" ilkesinin son halkası uzmandır.

## İstem v10 ile ikinci ölçüm (21.12.2026)

Silmenin yeniden tasarımından (istem v10) sonra küme bir kez daha ölçüldü: qwen %70,8, llama %70,8.
Silme 15 cümlede qwen 3 → 12, llama 6 → 15 oldu. Buna karşılık llama'nın `tek_hizmete_izin` sonucu 22/24'ten
8/24'e düştü. Bu sonuç görüldüğü için küme **bundan sonra "görülmüş" sayılır**: istemde yapılacak bir
düzeltme bu kümeyle değil, geliştirme kümesi ve dördüncü sınama kümesiyle (`datasets/sinama4/`) ölçülür.
Raporlar: `sonuclar/*-istem-v10.*`. Ayrıntı: `docs/test-kanitlari.md`, "Silmenin yeniden tasarımı ve istem v10".

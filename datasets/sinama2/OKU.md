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

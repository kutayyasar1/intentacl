# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v10 |
| Niyet cümlesi | 60 |
| Zaman | 2026-12-21T03:16:50.454204600Z |
| Toplam süre | 125 sn |

## Genel sonuç

**Doğruluk: %86,7** (52 / 60)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| DOGRU | 52 | %86,7 |
| YANLIS_DURUM | 6 | %10,0 |
| YANLIS_KURAL | 2 | %3,3 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| silme_belirsiz | 7 | 9 | %77,8 |
| silme_cift | 5 | 9 | %55,6 |
| silme_tek | 28 | 30 | %93,3 |
| silme_yok | 12 | 12 | %100,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 60 | %100,0 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 1944 ms |
| Ortalama gecikme | 2097 ms |
| Toplam token | 146031 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (8)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H3-T-05#1 | silme_tek | YANLIS_DURUM | Lose the catch-all block from lab_net to accounting, but keep both exceptions. | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (lab_net → accounting): [1200] izin lab_net → accounting tcp/https; [900] ret lab_net → accounting any/any; [1150] izin lab_net → accounting icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-05#2 | silme_tek | YANLIS_DURUM | For traffic from the student lab network to the accounting server, remove only the deny rule that matches every protocol and port, leaving the individual permits in place. | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (lab_net → accounting): [1200] izin lab_net → accounting tcp/https; [900] ret lab_net → accounting any/any; [1150] izin lab_net → accounting icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-C-01#1 | silme_cift | YANLIS_KURAL | Get rid of both blocks between guest_net and lab_net. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 3] DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any] |
| H3-C-01#2 | silme_cift | YANLIS_KURAL | Delete the rule denying all traffic from the guest Wi-Fi to the student lab network and its counterpart denying all traffic in the opposite direction. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any, SIL[aktif 3] DENY 10.0.5.0/24->10.0.3.0/24 ANY/any], gelen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.5.0/24 ANY/any] |
| H3-C-02#1 | silme_cift | YANLIS_DURUM | Can we scrap both rules that make it HTTPS only from staff_net to file_server? | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (staff_net → file_server): [950] ret staff_net → file_server any/any; [1250] izin staff_net → file_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-C-02#2 | silme_cift | YANLIS_DURUM | Please retire the two entries governing access from the employee office network to the internal file sharing server, including both the TCP port 443 permit and the general deny. | kural beklenirken belirsiz döndü: Silme isteğine birden fazla kural uyuyor (staff_net → file_server): [950] ret staff_net → file_server any/any; [1250] izin staff_net → file_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-B-02#1 | silme_belirsiz | YANLIS_DURUM | Pull the allow rule from mgmt_net to db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-02#3 | silme_belirsiz | YANLIS_DURUM | BT yönetim ağından ana veritabanı sunucusuna erişim izni veren kuralı silelim. | belirsiz beklenirken 1 kural üretildi |

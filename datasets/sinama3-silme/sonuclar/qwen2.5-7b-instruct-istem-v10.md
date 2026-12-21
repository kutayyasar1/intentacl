# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v10 |
| Niyet cümlesi | 60 |
| Zaman | 2026-12-21T03:14:26.197074300Z |
| Toplam süre | 185 sn |

## Genel sonuç

**Doğruluk: %71,7** (43 / 60)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| DOGRU | 43 | %71,7 |
| YANLIS_DURUM | 11 | %18,3 |
| YANLIS_KURAL | 6 | %10,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| silme_belirsiz | 4 | 9 | %44,4 |
| silme_cift | 7 | 9 | %77,8 |
| silme_tek | 21 | 30 | %70,0 |
| silme_yok | 11 | 12 | %91,7 |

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
| Ortanca gecikme | 2454 ms |
| Ortalama gecikme | 3084 ms |
| Toplam token | 164325 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (17)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H3-T-01#1 | silme_tek | YANLIS_DURUM | Can you drop the rule that lets guest_net use HTTPS on web_server? | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret guest_net → web_server tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1000] ret guest_net → web_server tcp/http; [1100] izin guest_net → web_server tcp/https; [1000] ret guest_net → web_server tcp/ssh. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-02#1 | silme_tek | YANLIS_KURAL | Lift the block so staff_net can reach file_server over RDP again. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.1.20/32 TCP/3389], gelen [ALLOW 10.0.4.0/24->10.0.1.20/32 TCP/3389] |
| H3-T-05#1 | silme_tek | YANLIS_KURAL | Lose the catch-all block from lab_net to accounting, but keep both exceptions. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/443, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any, SIL[aktif 2] DENY 10.0.5.0/24->10.0.2.10/32 ANY/any] |
| H3-T-05#3 | silme_tek | YANLIS_DURUM | Laboratuvar ağından muhasebe sunucusuna giden trafik için konan genel engeli kaldırın, iki izin kuralı da kalsın. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret lab_net → accounting tcp/https. Bu kaynak ile hedef arasındaki kurallar: [1200] izin lab_net → accounting tcp/https; [900] ret lab_net → accounting any/any; [1150] izin lab_net → accounting icmp/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-06#1 | silme_tek | YANLIS_KURAL | Take out the MySQL exception for web_server on db_server. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306], gelen [SIL[aktif 1] ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306, SIL[aktif 3] DENY 10.0.1.10/32->10.0.2.20/32 ANY/any] |
| H3-T-06#2 | silme_tek | YANLIS_DURUM | Withdraw the rule permitting the public website server to connect to TCP port 3306 on the main database server, retaining the general deny rule. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret web_server → db_server tcp/3306. Bu kaynak ile hedef arasındaki kurallar: [1350] izin web_server → db_server tcp/mysql; [1300] izin web_server → db_server icmp/any; [1000] ret web_server → db_server any/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-06#3 | silme_tek | YANLIS_DURUM | Web sunucusunun ana veritabanı sunucusuna MySQL üzerinden bağlanmasına izin veren kuralı silelim, genel engel kalsın. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret web_server → db_server tcp/mysql. Bu kaynak ile hedef arasındaki kurallar: [1350] izin web_server → db_server tcp/mysql; [1300] izin web_server → db_server icmp/any; [1000] ret web_server → db_server any/any. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-T-07#1 | silme_tek | YANLIS_KURAL | Lift the ICMP block from staff_net to lab_net, just in that direction. | kurallar farklı: beklenen [SIL[aktif 4] DENY 10.0.4.0/24->10.0.5.0/24 ICMP/any], gelen [ALLOW 10.0.4.0/24->10.0.5.0/24 ICMP/any, DENY 10.0.5.0/24->10.0.4.0/24 ICMP/any] |
| H3-T-08#1 | silme_tek | YANLIS_KURAL | Can we ditch the blanket allow from mgmt_net to accounting and keep the blocks? | kurallar farklı: beklenen [SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any], gelen [DENY 10.0.9.0/24->10.0.2.10/32 TCP/3389, DENY 10.0.9.0/24->10.0.2.10/32 TCP/80, SIL[aktif 3] ALLOW 10.0.9.0/24->10.0.2.10/32 ANY/any] |
| H3-C-02#2 | silme_cift | YANLIS_DURUM | Please retire the two entries governing access from the employee office network to the internal file sharing server, including both the TCP port 443 permit and the general deny. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret staff_net → file_server tcp/https. Bu kaynak ile hedef arasındaki kurallar: [950] ret staff_net → file_server any/any; [1250] izin staff_net → file_server tcp/https. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H3-C-03#1 | silme_cift | YANLIS_KURAL | Lift the RDP and plain HTTP blocks from mgmt_net to web_server. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.9.0/24->10.0.1.10/32 TCP/3389, SIL[aktif 4] DENY 10.0.9.0/24->10.0.1.10/32 TCP/80], gelen [ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/3389, ALLOW 10.0.9.0/24->10.0.1.10/32 TCP/80] |
| H3-Y-03#1 | silme_yok | YANLIS_DURUM | Get rid of the rule that lets lab_net use MySQL on db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-01#1 | silme_belirsiz | YANLIS_DURUM | Can you take out the rule from web_server to file_server? | belirsiz beklenirken 2 kural üretildi |
| H3-B-01#2 | silme_belirsiz | YANLIS_DURUM | Please delete the access control entry whose source is the public company website server and whose destination is the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H3-B-02#1 | silme_belirsiz | YANLIS_DURUM | Pull the allow rule from mgmt_net to db_server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-02#2 | silme_belirsiz | YANLIS_DURUM | Withdraw the entry granting the IT management network access to the main database server. | belirsiz beklenirken 1 kural üretildi |
| H3-B-02#3 | silme_belirsiz | YANLIS_DURUM | BT yönetim ağından ana veritabanı sunucusuna erişim izni veren kuralı silelim. | belirsiz beklenirken 1 kural üretildi |

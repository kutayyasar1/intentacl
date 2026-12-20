# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v8 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-20T23:22:12.732838100Z |
| Toplam süre | 525 sn |

## Genel sonuç

**Doğruluk: %80,0** (96 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 1 | %0,8 |
| DOGRU | 96 | %80,0 |
| YANLIS_DURUM | 13 | %10,8 |
| YANLIS_KURAL | 10 | %8,3 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 0 | 9 | %0,0 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 17 | 18 | %94,4 |
| icmp_engelleme | 8 | 9 | %88,9 |
| iki_yonlu_engelleme | 7 | 9 | %77,8 |
| silme | 11 | 15 | %73,3 |
| tam_engelleme | 18 | 18 | %100,0 |
| tek_hizmete_izin | 18 | 24 | %75,0 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 93 | %77,5 |
| 2 | 26 | %21,7 |
| 3 | 1 | %0,8 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,8 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3873 ms |
| Ortalama gecikme | 4305 ms |
| Toplam token | 293814 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (24)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H-T2-01#2 | tek_hizmete_izin | YANLIS_KURAL | For requests from staff_net to the company website server, let TCP port 443 through and refuse everything else. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/443, DENY 10.0.4.0/24->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.1.10/32 TCP/443, DENY 10.0.4.0/24->10.0.1.10/32 TCP/any] |
| H-T2-03#2 | tek_hizmete_izin | YANLIS_KURAL | For invoice delivery, accept connections from accounting to the company mail server on TCP port 25 and reject all other traffic from that host to the mail server. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.1.30/32 TCP/25, DENY 10.0.2.10/32->10.0.1.30/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.1.30/32 TCP/25, DENY 10.0.2.10/32->10.0.1.30/32 TCP/any] |
| H-T2-04#3 | tek_hizmete_izin | YANLIS_KURAL | Yönetim ağından SDN denetleyicisine yalnızca SSH üzerinden erişilebilsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.0.254/32 TCP/22, DENY 10.0.9.0/24->10.0.0.254/32 ANY/any], gelen [ALLOW 10.0.9.0/24->10.0.0.254/32 TCP/22, DENY 10.0.9.0/24->10.0.0.254/32 TCP/any] |
| H-T2-05#1 | tek_hizmete_izin | YANLIS_KURAL | Give the student lab RDP and nothing else on file_server. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.5.0/24->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.1.20/32 TCP/3389, DENY 10.0.5.0/24->10.0.1.20/32 TCP/any] |
| H-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | For lab_net, make plain HTTP the only way to reach accounting. | kurallar farklı: beklenen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/80, DENY 10.0.5.0/24->10.0.2.10/32 ANY/any], gelen [ALLOW 10.0.5.0/24->10.0.2.10/32 TCP/80, DENY 10.0.5.0/24->10.0.2.10/32 TCP/any] |
| H-T2-07#3 | tek_hizmete_izin | YANLIS_DURUM | Öğrenci laboratuvarı ağından muhasebe sunucusuna yalnızca HTTP üzerinden erişilebilsin. | kural beklenirken belirsiz döndü: Hangi kaynağın kastedildiğini belirtir misiniz? Öğrenci laboratuvarı ağından muhasebe sunucusına yalnızca HTTP üzerinden erişilebilsin isteğinde, hangi kaynağın erişimi kısıtlanacağını ve hangi hedefin erişimi açılabileceğini belirtmek gerekmektedir. |
| H-T3-02#2 | hizmet_engelleme | YANLIS_KURAL | We need the main database server to reject connections to TCP port 3306 originating anywhere on staff_net. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.2.20/32 TCP/3306], gelen [DENY 10.0.4.0/24->any TCP/3306] |
| H-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between guest_net and the DMZ, please. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.0/24 ANY/any] |
| H-T4-03#2 | iki_yonlu_engelleme | CEVIRILEMEDI | Following the audit, we need a complete traffic block in both directions between the public website host and the accounting server. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama hata döndürdü (HTTP 500): {"error":"prediction aborted, token repeat limit reached"} |
| H-T5-03#1 | herkese_hizmet_engelleme | YANLIS_KURAL | Block DNS over UDP to the controller for everyone. | kurallar farklı: beklenen [DENY any->10.0.0.254/32 UDP/53], gelen [DENY any->10.0.0.254/32 UDP/any] |
| H-T6-02#2 | icmp_engelleme | YANLIS_KURAL | For the company email server, discard incoming ICMP packets that originate on the office network. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.1.30/32 ICMP/any], gelen [DENY 10.0.4.0/24->any ICMP/any] |
| H-S1-01#1 | silme | YANLIS_DURUM | Scrap the HTTPS allow rule from staff_net to accounting. | kural beklenirken belirsiz döndü: Hangi HTTPS trafiğine izin veren kuralı silmek istediğinizi belirtir misiniz? |
| H-S1-01#2 | silme | YANLIS_DURUM | The exception granting the office network access to TCP port 443 on the accounting server has expired, so please delete it. | kural beklenirken belirsiz döndü: Hangi kuralın silinmesi istendiğini belirtmek için lütfen kaynak ağ, hedef ağ ve protokol bilgilerini sağlayın. |
| H-S1-01#3 | silme | YANLIS_DURUM | Ofis ağından muhasebe sunucusuna HTTPS erişimi veren izin kuralını silebilir misiniz? | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H-S1-03#3 | silme | YANLIS_KURAL | Yönetim ağından dosya sunucusuna uzak masaüstü bağlantısını engelleyen kuralı siler misiniz? | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.20/32 TCP/3389], gelen [SIL[aktif 2] DENY 10.0.4.0/24->10.0.1.20/32 TCP/3389, SIL[aktif 3] DENY 10.0.9.0/24->10.0.1.20/32 TCP/3389] |
| H-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Keep those flagged machines off SSH on the controller. | belirsiz beklenirken 1 kural üretildi |
| H-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Could you deny SSH access to the SDN controller from the computers singled out in the last review? | belirsiz beklenirken 1 kural üretildi |
| H-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Son kontrolde işaretlediğimiz makinelerden SDN denetleyicisine SSH erişimini kapatır mısınız? | belirsiz beklenirken 1 kural üretildi |
| H-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Stop the lab from using RDP on the machines on that list. | belirsiz beklenirken 1 kural üretildi |
| H-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Please prevent remote desktop connections from lab_net to the computers we listed in the meeting notes. | belirsiz beklenirken 1 kural üretildi |
| H-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarından toplantıda listelediğimiz makinelere uzak masaüstü erişimini kapatalım. | belirsiz beklenirken 1 kural üretildi |
| H-B1-03#1 | belirsiz_niyet | YANLIS_DURUM | Can we close those ports on file_server to staff_net? | belirsiz beklenirken 2 kural üretildi |
| H-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | The audit mentioned a few services on the file server that we need to block for the office network. | belirsiz beklenirken 1 kural üretildi |
| H-B1-03#3 | belirsiz_niyet | YANLIS_DURUM | Denetimde konuştuğumuz portları dosya sunucusunda ofis ağına kapatabilir miyiz? | belirsiz beklenirken 2 kural üretildi |

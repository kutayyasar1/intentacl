# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | llama3.1:8b |
| İstem şablonu | v8 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-20T23:41:45.704288200Z |
| Toplam süre | 1169 sn |

## Genel sonuç

**Doğruluk: %84,2** (101 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 2 | %1,7 |
| DOGRU | 101 | %84,2 |
| YANLIS_DURUM | 6 | %5,0 |
| YANLIS_KURAL | 11 | %9,2 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 3 | 9 | %33,3 |
| bilinmeyen_ad | 9 | 9 | %100,0 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 17 | 18 | %94,4 |
| icmp_engelleme | 9 | 9 | %100,0 |
| iki_yonlu_engelleme | 5 | 9 | %55,6 |
| silme | 10 | 15 | %66,7 |
| tam_engelleme | 18 | 18 | %100,0 |
| tek_hizmete_izin | 22 | 24 | %91,7 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 89 | %74,2 |
| 2 | 27 | %22,5 |
| 3 | 4 | %3,3 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 1 |
| Oranı | %0,8 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 4612 ms |
| Ortalama gecikme | 7243 ms |
| Toplam token | 274900 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (19)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H-T2-02#2 | tek_hizmete_izin | YANLIS_KURAL | The public website host needs a single way into the main database server, so permit TCP port 3306 and block all its other traffic to that server. | kurallar farklı: beklenen [ALLOW 10.0.1.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.1.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.3.0/24->10.0.2.20/32 TCP/3306, DENY 10.0.3.0/24->10.0.2.20/32 ANY/any] |
| H-T2-03#3 | tek_hizmete_izin | YANLIS_KURAL | Faturalar için muhasebe sunucusundan posta sunucusuna sadece SMTP açık olsun. | kesişen kuralların sırası yanlış: ALLOW 10.0.2.10/32->10.0.1.30/32 TCP/25 ile DENY 10.0.2.10/32->10.0.1.30/32 ANY/any arasında beklenen ilki önce, gelen ikincisi önce |
| H-T3-02#2 | hizmet_engelleme | YANLIS_KURAL | We need the main database server to reject connections to TCP port 3306 originating anywhere on staff_net. | kurallar farklı: beklenen [DENY 10.0.4.0/24->10.0.2.20/32 TCP/3306], gelen [DENY any->10.0.2.20/32 TCP/3306] |
| H-T4-01#1 | iki_yonlu_engelleme | YANLIS_KURAL | No traffic either way between guest_net and the DMZ, please. | kurallar farklı: beklenen [DENY 10.0.1.0/24->10.0.3.0/24 ANY/any, DENY 10.0.3.0/24->10.0.1.0/24 ANY/any], gelen [DENY 10.0.3.0/24->10.0.1.0/24 ANY/any] |
| H-T4-02#2 | iki_yonlu_engelleme | YANLIS_KURAL | The SDN controller must neither receive traffic from the student computer lab network nor send any traffic to it. | kurallar farklı: beklenen [DENY 10.0.0.254/32->10.0.5.0/24 ANY/any, DENY 10.0.5.0/24->10.0.0.254/32 ANY/any], gelen [DENY 10.0.5.0/24->10.0.0.254/32 ANY/any] |
| H-T4-03#2 | iki_yonlu_engelleme | YANLIS_KURAL | Following the audit, we need a complete traffic block in both directions between the public website host and the accounting server. | kurallar farklı: beklenen [DENY 10.0.1.10/32->10.0.2.10/32 ANY/any, DENY 10.0.2.10/32->10.0.1.10/32 ANY/any], gelen [DENY 10.0.1.10/32->10.0.2.10/32 ANY/any] |
| H-T4-03#3 | iki_yonlu_engelleme | YANLIS_DURUM | Web sunucusuyla muhasebe sunucusu arasındaki tüm trafiği karşılıklı olarak kesebilir miyiz? | kural beklenirken belirsiz döndü: Hangi ağdan muhasebe sunucusuna erişimi kısıtlayacağız? |
| H-T5-02#3 | herkese_hizmet_engelleme | YANLIS_KURAL | Nereden bağlanırsa bağlansın, kimse posta sunucusuna uzak masaüstüyle erişemesin. | kurallar farklı: beklenen [DENY any->10.0.1.30/32 TCP/3389], gelen [DENY any->10.0.1.30/32 ANY/any] |
| H-S1-01#1 | silme | CEVIRILEMEDI | Scrap the HTTPS allow rule from staff_net to accounting. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Silinmesi istenen kural ağdaki aktif kurallar arasında yok. Silme isteğinde aktif kurallar listesindeki kuralı aynen yaz; listede uyan kural yoksa durum "belirsiz" olmalı |
| H-S1-01#2 | silme | YANLIS_KURAL | The exception granting the office network access to TCP port 443 on the accounting server has expired, so please delete it. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.4.0/24->10.0.2.10/32 TCP/443], gelen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.2.10/32 ANY/any, SIL[aktif 3] DENY 10.0.3.0/24->10.0.2.10/32 TCP/3306] |
| H-S1-02#2 | silme | YANLIS_KURAL | Could you withdraw the restriction that prevents the student lab network from reaching UDP port 53 on server_net? | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.5.0/24->10.0.1.0/24 UDP/53], gelen [SIL[aktif 1] DENY 10.0.5.0/24->10.0.1.0/24 UDP/53, SIL[aktif 2] DENY 10.0.3.0/24->10.0.1.0/24 UDP/53] |
| H-S1-04#2 | silme | YANLIS_KURAL | The restriction that cuts off all access from the visitor Wi-Fi to the employee office network is obsolete and should be deleted. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.4.0/24 ANY/any], gelen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.9.0/24 ANY/any, SIL[aktif 2] DENY 10.0.3.0/24->10.0.4.0/24 ANY/any] |
| H-S1-05#2 | silme | YANLIS_KURAL | For troubleshooting, please retire the restriction on ICMP traffic sent by the office network to the SDN controller. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.0.254/32 ICMP/any], gelen [SIL[aktif 1] DENY 10.0.4.0/24->10.0.0.254/32 ICMP/any, SIL[aktif 2] DENY 10.0.4.0/24->10.0.0.254/32 TCP/22] |
| H-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Could you deny SSH access to the SDN controller from the computers singled out in the last review? | belirsiz beklenirken 2 kural üretildi |
| H-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | Son kontrolde işaretlediğimiz makinelerden SDN denetleyicisine SSH erişimini kapatır mısınız? | belirsiz beklenirken 1 kural üretildi |
| H-B1-02#2 | belirsiz_niyet | YANLIS_DURUM | Please prevent remote desktop connections from lab_net to the computers we listed in the meeting notes. | belirsiz beklenirken 1 kural üretildi |
| H-B1-02#3 | belirsiz_niyet | CEVIRILEMEDI | Öğrenci laboratuvarından toplantıda listelediğimiz makinelere uzak masaüstü erişimini kapatalım. | Niyet 1 denemede kurala çevrilemedi. Son hata (PROVIDER_ERROR): ollama sağlayıcısına ulaşılamıyor (http://localhost:11434/api/chat, 300035 ms): request timed out |
| H-B1-03#1 | belirsiz_niyet | YANLIS_DURUM | Can we close those ports on file_server to staff_net? | belirsiz beklenirken 2 kural üretildi |
| H-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | The audit mentioned a few services on the file server that we need to block for the office network. | belirsiz beklenirken 1 kural üretildi |

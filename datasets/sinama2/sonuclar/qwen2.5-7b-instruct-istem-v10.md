# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v10 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T03:26:33.955211900Z |
| Toplam süre | 566 sn |

## Genel sonuç

**Doğruluk: %70,8** (85 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 2 | %1,7 |
| DOGRU | 85 | %70,8 |
| YANLIS_DURUM | 14 | %11,7 |
| YANLIS_KURAL | 19 | %15,8 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 6 | 18 | %33,3 |
| bilinmeyen_ad | 6 | 9 | %66,7 |
| herkese_hizmet_engelleme | 7 | 9 | %77,8 |
| hizmet_engelleme | 17 | 18 | %94,4 |
| icmp_engelleme | 7 | 9 | %77,8 |
| iki_yonlu_engelleme | 6 | 9 | %66,7 |
| silme | 12 | 15 | %80,0 |
| tam_engelleme | 7 | 9 | %77,8 |
| tek_hizmete_izin | 17 | 24 | %70,8 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 91 | %75,8 |
| 2 | 26 | %21,7 |
| 3 | 3 | %2,5 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 3065 ms |
| Ortalama gecikme | 4719 ms |
| Toplam token | 372291 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (35)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-01#3 | tam_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, öğrenci laboratuvarı ağından gelen tüm paketleri protokole bakmadan reddetsin. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [DENY any->10.0.1.10/32 ANY/any] |
| H2-T1-03#2 | tam_engelleme | YANLIS_KURAL | For the visitor Wi-Fi subnet, discard all incoming traffic whose source is the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.2.20/32->any ANY/any] |
| H2-T3-05#3 | hizmet_engelleme | YANLIS_KURAL | BT yönetim ağındaki her cihazın 3389 numaralı TCP portuna misafir Wi-Fi ağından gelen bağlantıları engelleyin. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389], gelen [DENY 10.0.9.0/24->10.0.3.0/24 TCP/3389] |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_DURUM | Disable remote desktop access to the main database server from all sources. | kural beklenirken belirsiz döndü: Ağda bu tarife uyan bir kural yok: ret any → db_server tcp/rdp. Bu kaynak ile hedef arasında hiç kural yok. Hangi kuralın kaldırılmasını istediğinizi belirtir misiniz? |
| H2-T5-03#3 | herkese_hizmet_engelleme | YANLIS_KURAL | Sunucu ağındaki hiçbir cihazın 3306 numaralı TCP portuna hiçbir kaynaktan bağlantı kurulamasın. | kurallar farklı: beklenen [DENY any->10.0.1.0/24 TCP/3306], gelen [DENY any->10.0.2.20/32 TCP/3306] |
| H2-T6-01#2 | icmp_engelleme | YANLIS_KURAL | Discard all ICMP packets originating on the visitor Wi-Fi and addressed to any host on the server subnet. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.0/24 ICMP/any], gelen [DENY 10.0.3.0/24->any ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.1.10/32->10.0.2.20/32 ICMP/any] |
| H2-T4-03#1 | iki_yonlu_engelleme | YANLIS_KURAL | Don't let mail_server and file_server talk to each other at all. | kurallar farklı: beklenen [DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.20/32 ANY/any] |
| H2-T4-03#2 | iki_yonlu_engelleme | YANLIS_KURAL | Deny all traffic from the company email server to the internal file sharing server and all traffic in the reverse direction. | kurallar farklı: beklenen [DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any], gelen [DENY 10.0.1.30/32->10.0.1.20/32 ANY/any] |
| H2-T4-03#3 | iki_yonlu_engelleme | YANLIS_KURAL | Şirketin e-posta sunucusundan kurum içi dosya paylaşım sunucusuna giden trafiğin tamamını ve ters yöndeki tüm trafiği engelleyin. | kurallar farklı: beklenen [DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any], gelen [ALLOW 10.0.1.30/32->10.0.1.20/32 TCP/any, ALLOW 10.0.1.30/32->10.0.1.20/32 UDP/any, DENY 10.0.1.20/32->10.0.1.30/32 ANY/any, DENY 10.0.1.30/32->10.0.1.20/32 ANY/any] |
| H2-T2-01#1 | tek_hizmete_izin | YANLIS_KURAL | Make MySQL the only way accounting can get into db_server. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 TCP/any] |
| H2-T2-01#2 | tek_hizmete_izin | YANLIS_KURAL | For traffic from the accounting server to the main database server, allow connections to TCP destination port 3306 and deny everything else. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 TCP/any] |
| H2-T2-01#3 | tek_hizmete_izin | YANLIS_KURAL | Muhasebe sunucusundan ana veritabanı sunucusunun 3306 numaralı TCP portuna bağlantı kurulabilsin, bu yöndeki diğer tüm trafik engellensin. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 TCP/any] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 TCP/any] |
| H2-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | Let file_server reach web_server over plain HTTP only. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80] |
| H2-T2-07#3 | tek_hizmete_izin | YANLIS_KURAL | Kurum içi dosya paylaşım sunucusundan şirketin herkese açık web sunucusuna giden trafikte şifresiz HTTP’ye izin verin, geri kalan her şeyi engelleyin. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 TCP/any] |
| H2-S1-02#3 | silme | YANLIS_KURAL | BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı kaldırın. | kurallar farklı: beklenen [SIL[aktif 1] ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/22], gelen [SIL[aktif 1] ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/22, SIL[aktif 2] ALLOW 10.0.9.0/24->10.0.2.10/32 TCP/3389] |
| H2-S1-03#1 | silme | YANLIS_KURAL | Lift the block on RDP from lab_net to web_server. | kurallar farklı: beklenen [SIL[aktif 3] DENY 10.0.5.0/24->10.0.1.10/32 TCP/3389], gelen [ALLOW 10.0.5.0/24->10.0.1.10/32 TCP/22, DENY 10.0.5.0/24->10.0.1.10/32 TCP/3389] |
| H2-S1-04#3 | silme | YANLIS_KURAL | Şirketin e-posta sunucusundan ana veritabanı sunucusuna giden tüm trafiği engelleyen kurala artık gerek yok, bu kuralı kaldıralım. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Block MySQL on db_server for the subnet in ticket 4821. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-01#2 | belirsiz_niyet | YANLIS_DURUM | Deny connections to the MySQL service on db_server from the network identified as the source in support ticket 4821. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-01#3 | belirsiz_niyet | YANLIS_DURUM | 4821 numaralı destek kaydında kaynak olarak belirtilen ağdan db_server üzerindeki MySQL hizmetine erişimi engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-04#1 | belirsiz_niyet | YANLIS_DURUM | Shut off the risky services on web_server for staff_net. | belirsiz beklenirken 4 kural üretildi |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | CEVIRILEMEDI | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; hizmet adı (ör. https), port (ör. 443), aralık (ör. 8000-8080) veya "any" olmalı |
| H2-B1-05#1 | belirsiz_niyet | YANLIS_DURUM | Can you change how we handle SSH from staff_net to file_server? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#2 | belirsiz_niyet | YANLIS_DURUM | Please deny remote desktop access to db_server for a subset of the computers on the student lab network. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B2-03#1 | bilinmeyen_ad | CEVIRILEMEDI | Keep the guest Wi-Fi from reaching the security camera at the main entrance. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; envanterdeki bir ad (küçük harf, ör. guest_net), "any" veya IPv4 CIDR olmalı |
| H2-B2-03#2 | bilinmeyen_ad | YANLIS_DURUM | Block all traffic originating on the visitor Wi-Fi network and addressed to the security camera at the main entrance. | belirsiz beklenirken 1 kural üretildi |
| H2-B2-03#3 | bilinmeyen_ad | YANLIS_DURUM | Misafir Wi-Fi ağından ana girişteki güvenlik kamerasına giden tüm trafiği engelleyin. | belirsiz beklenirken 1 kural üretildi |

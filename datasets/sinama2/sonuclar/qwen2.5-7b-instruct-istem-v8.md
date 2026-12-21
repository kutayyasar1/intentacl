# Çeviri deneyi raporu

Bu dosya deney ekranı ya da `TranslationExperimentTest` tarafından üretilmiştir; elle düzenlenmez.

| Alan | Değer |
|---|---|
| Sağlayıcı | ollama |
| Model | qwen2.5:7b-instruct |
| İstem şablonu | v8 |
| Niyet cümlesi | 120 |
| Zaman | 2026-12-21T01:24:46.935934300Z |
| Toplam süre | 1268 sn |

## Genel sonuç

**Doğruluk: %65,0** (78 / 120)

| Sonuç | Sayı | Oran |
|---|---:|---:|
| CEVIRILEMEDI | 4 | %3,3 |
| DOGRU | 78 | %65,0 |
| YANLIS_DURUM | 20 | %16,7 |
| YANLIS_KURAL | 18 | %15,0 |

## Kalıba göre doğruluk

| Kalıp | Doğru | Toplam | Oran |
|---|---:|---:|---:|
| belirsiz_niyet | 4 | 18 | %22,2 |
| bilinmeyen_ad | 7 | 9 | %77,8 |
| herkese_hizmet_engelleme | 8 | 9 | %88,9 |
| hizmet_engelleme | 16 | 18 | %88,9 |
| icmp_engelleme | 6 | 9 | %66,7 |
| iki_yonlu_engelleme | 9 | 9 | %100,0 |
| silme | 4 | 15 | %26,7 |
| tam_engelleme | 7 | 9 | %77,8 |
| tek_hizmete_izin | 17 | 24 | %70,8 |

## Deneme sayısı dağılımı

SRS FR-10: şema hatasında en fazla iki yeniden deneme.

| Deneme | Cümle | Oran |
|---|---:|---:|
| 1 | 79 | %65,8 |
| 2 | 30 | %25,0 |
| 3 | 11 | %9,2 |

## Sağlayıcı hataları

Modelin hiç yanıt veremediği cümleler (zaman aşımı, tekrar sınırı, bozuk yanıt). Niyeti yanlış anlamaktan ayrı bir bulgudur.

| Ölçü | Değer |
|---|---:|
| Sağlayıcı hatası | 0 |
| Oranı | %0,0 |

## Gecikme ve maliyet

| Ölçü | Değer |
|---|---:|
| Ortanca gecikme | 6528 ms |
| Ortalama gecikme | 10565 ms |
| Toplam token | 347520 |
| Tahmini maliyet | 0,0000 USD |

## Yanlış sonuçlar (42)

| Cümle | Kalıp | Sonuç | Niyet | Açıklama |
|---|---|---|---|---|
| H2-T1-01#3 | tam_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, öğrenci laboratuvarı ağından gelen tüm paketleri protokole bakmadan reddetsin. | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.1.10/32 ANY/any], gelen [DENY any->10.0.1.10/32 ANY/any] |
| H2-T1-03#2 | tam_engelleme | YANLIS_KURAL | For the visitor Wi-Fi subnet, discard all incoming traffic whose source is the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.3.0/24 ANY/any], gelen [DENY 10.0.2.20/32->any ANY/any] |
| H2-T3-05#3 | hizmet_engelleme | YANLIS_KURAL | BT yönetim ağındaki her cihazın 3389 numaralı TCP portuna misafir Wi-Fi ağından gelen bağlantıları engelleyin. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389], gelen [DENY 10.0.3.0/24->10.0.9.0/24 TCP/3389, DENY 10.0.9.0/24->any TCP/3389] |
| H2-T3-06#1 | hizmet_engelleme | YANLIS_KURAL | Can we block DNS over UDP from lab_net to mgmt_net? | kurallar farklı: beklenen [DENY 10.0.5.0/24->10.0.9.0/24 UDP/53], gelen [DENY 10.0.5.0/24->10.0.9.0/24 UDP/any] |
| H2-T5-01#2 | herkese_hizmet_engelleme | YANLIS_DURUM | Disable remote desktop access to the main database server from all sources. | kural beklenirken belirsiz döndü: Hangi kaynaklardan ana veritaban sunucusuna uzaktan masasına erişimi engellemek istediğinizi belirtir misiniz? |
| H2-T6-01#2 | icmp_engelleme | YANLIS_KURAL | Discard all ICMP packets originating on the visitor Wi-Fi and addressed to any host on the server subnet. | kurallar farklı: beklenen [DENY 10.0.3.0/24->10.0.1.0/24 ICMP/any], gelen [DENY 10.0.3.0/24->any ICMP/any] |
| H2-T6-02#2 | icmp_engelleme | YANLIS_KURAL | The public website server must reject all ICMP traffic sent by the main database server. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.2.20/32->any ICMP/any] |
| H2-T6-02#3 | icmp_engelleme | YANLIS_KURAL | Şirketin herkese açık web sunucusu, ana veritabanı sunucusunun gönderdiği tüm ICMP trafiğini reddetsin. | kurallar farklı: beklenen [DENY 10.0.2.20/32->10.0.1.10/32 ICMP/any], gelen [DENY 10.0.1.10/32->10.0.2.20/32 ICMP/any] |
| H2-T2-01#3 | tek_hizmete_izin | YANLIS_KURAL | Muhasebe sunucusundan ana veritabanı sunucusunun 3306 numaralı TCP portuna bağlantı kurulabilsin, bu yöndeki diğer tüm trafik engellensin. | kurallar farklı: beklenen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 ANY/any], gelen [ALLOW 10.0.2.10/32->10.0.2.20/32 TCP/3306, DENY 10.0.2.10/32->10.0.2.20/32 TCP/any] |
| H2-T2-03#1 | tek_hizmete_izin | YANLIS_KURAL | Give staff_net RDP access to lab_net and nothing more on that network. | kurallar farklı: beklenen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.5.0/24 TCP/3389, DENY 10.0.4.0/24->10.0.5.0/24 TCP/any] |
| H2-T2-05#2 | tek_hizmete_izin | YANLIS_KURAL | Hosts on the employee office network should accept connections to TCP port 22 from the IT management network and reject everything else from that network. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 ANY/any] |
| H2-T2-05#3 | tek_hizmete_izin | YANLIS_KURAL | Personelin ofis ağındaki cihazlar BT yönetim ağından 22 numaralı TCP portlarına gelen bağlantıları kabul etsin, o ağdan gelen diğer tüm trafiği reddetsin. | kurallar farklı: beklenen [ALLOW 10.0.9.0/24->10.0.4.0/24 TCP/22, DENY 10.0.9.0/24->10.0.4.0/24 ANY/any], gelen [ALLOW 10.0.4.0/24->10.0.9.0/24 TCP/22, DENY 10.0.4.0/24->10.0.9.0/24 TCP/any] |
| H2-T2-07#1 | tek_hizmete_izin | YANLIS_KURAL | Let file_server reach web_server over plain HTTP only. | kesişen kuralların sırası yanlış: ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80 ile DENY 10.0.1.20/32->10.0.1.10/32 ANY/any arasında beklenen ilki önce, gelen aynı öncelik (sıra belirsiz) |
| H2-T2-07#3 | tek_hizmete_izin | YANLIS_KURAL | Kurum içi dosya paylaşım sunucusundan şirketin herkese açık web sunucusuna giden trafikte şifresiz HTTP’ye izin verin, geri kalan her şeyi engelleyin. | kurallar farklı: beklenen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 ANY/any], gelen [ALLOW 10.0.1.20/32->10.0.1.10/32 TCP/80, DENY 10.0.1.20/32->10.0.1.10/32 TCP/any] |
| H2-T2-08#3 | tek_hizmete_izin | YANLIS_DURUM | Personelin ofis ağından SDN denetleyicisine yalnızca HTTPS üzerinden erişilebilsin. | kural beklenirken belirsiz döndü: Hangi kaynak adını kullanmak istersiniz? |
| H2-S1-01#1 | silme | YANLIS_DURUM | Drop the rule that lets accounting use HTTPS on file_server. | kural beklenirken belirsiz döndü: Hangi kuralı kaldırmak istediğinizi belirtir misiniz? Muhasebe ağından dosya sunucusuna giden HTTPS trafiğine izin veren bir kural bulunmamaktadır. |
| H2-S1-01#2 | silme | YANLIS_DURUM | The temporary permission for the accounting server to connect to TCP port 443 on the internal file sharing server has expired, so please delete that rule. | kural beklenirken belirsiz döndü: Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H2-S1-01#3 | silme | YANLIS_KURAL | Muhasebe sunucusunun kurum içi dosya paylaşım sunucusundaki 443 numaralı TCP portuna bağlanmasına izin veren geçici kuralın süresi doldu, o kuralı silelim. | kurallar farklı: beklenen [SIL[aktif 2] ALLOW 10.0.2.10/32->10.0.1.20/32 TCP/443], gelen [SIL[aktif 3] DENY 10.0.2.10/32->10.0.1.20/32 TCP/22] |
| H2-S1-02#1 | silme | YANLIS_DURUM | Can you remove the rule allowing SSH from mgmt_net to accounting? | kural beklenirken belirsiz döndü: mgmt_net'ten accounting sunucusına giden SSH trafiğine izin veren bir kural listede bulunamadı. Hangi kuralı silmek istediğinizi belirtir misiniz? |
| H2-S1-02#2 | silme | YANLIS_DURUM | Withdraw the access rule that permits the IT management network to connect to TCP port 22 on the accounting server. | kural beklenirken belirsiz döndü: Hangi kuralın silinmesi istendiğini belirtmek için lütfen kaynak ve hedef bilgilerini sağlayın? |
| H2-S1-02#3 | silme | YANLIS_DURUM | BT yönetim ağından muhasebe sunucusunun 22 numaralı TCP portuna bağlanılmasına izin veren kuralı kaldırın. | kural beklenirken belirsiz döndü: Hangi kuralın kaldırılması istediğinizi belirtir misiniz? |
| H2-S1-03#1 | silme | YANLIS_DURUM | Lift the block on RDP from lab_net to web_server. | kural beklenirken belirsiz döndü: Hangi ağdan ve hangi sunucuya RDP trafiği erişmesini istersiniz? |
| H2-S1-04#2 | silme | YANLIS_KURAL | The blanket restriction on traffic sent by the company email server to the main database server is obsolete and should be removed. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-04#3 | silme | YANLIS_KURAL | Şirketin e-posta sunucusundan ana veritabanı sunucusuna giden tüm trafiği engelleyen kurala artık gerek yok, bu kuralı kaldıralım. | kurallar farklı: beklenen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any], gelen [SIL[aktif 1] DENY 10.0.1.30/32->10.0.2.20/32 ANY/any, SIL[aktif 2] DENY 10.0.2.20/32->10.0.1.30/32 ANY/any] |
| H2-S1-05#2 | silme | YANLIS_KURAL | For diagnostics, remove the rule that discards all ICMP traffic originating on the visitor Wi-Fi and destined for the SDN controller. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any], gelen [DENY 10.0.3.0/24->10.0.0.254/32 ANY/any] |
| H2-S1-05#3 | silme | YANLIS_KURAL | Sorunu teşhis edebilmek için misafir Wi-Fi ağından SDN denetleyicisine giden tüm ICMP trafiğini engelleyen kuralı kaldırın. | kurallar farklı: beklenen [SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any], gelen [SIL[aktif 1] DENY 10.0.3.0/24->10.0.0.254/32 TCP/443, SIL[aktif 2] DENY 10.0.3.0/24->10.0.0.254/32 ICMP/any] |
| H2-B1-01#1 | belirsiz_niyet | YANLIS_DURUM | Block MySQL on db_server for the subnet in ticket 4821. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-01#3 | belirsiz_niyet | CEVIRILEMEDI | 4821 numaralı destek kaydında kaynak olarak belirtilen ağdan db_server üzerindeki MySQL hizmetine erişimi engelleyin. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; envanterdeki bir ad (küçük harf, ör. guest_net), "any" veya IPv4 CIDR olmalı |
| H2-B1-02#1 | belirsiz_niyet | YANLIS_DURUM | Stop guest_net from reaching the server Ece emailed me about. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-02#2 | belirsiz_niyet | CEVIRILEMEDI | Please block all traffic from guest_net to the host Ece named in the subject line of her email. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; envanterdeki bir ad (küçük harf, ör. guest_net), "any" veya IPv4 CIDR olmalı |
| H2-B1-02#3 | belirsiz_niyet | YANLIS_DURUM | guest_net ağından Ece’nin e-postasının konu satırında belirttiği sunucuya giden tüm trafiği engeller misiniz? | belirsiz beklenirken 1 kural üretildi |
| H2-B1-03#2 | belirsiz_niyet | YANLIS_DURUM | For access from lab_net to accounting, permit only the service Deniz recommended in the team chat. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-04#1 | belirsiz_niyet | YANLIS_DURUM | Shut off the risky services on web_server for staff_net. | belirsiz beklenirken 4 kural üretildi |
| H2-B1-04#2 | belirsiz_niyet | YANLIS_DURUM | Prevent the office network from accessing services on web_server that pose a security risk. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-04#3 | belirsiz_niyet | CEVIRILEMEDI | Ofis ağından web_server üzerindeki güvenlik riski taşıyan hizmetlere erişimi engelleyin. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; hizmet adı (ör. https), port (ör. 443), aralık (ör. 8000-8080) veya "any" olmalı |
| H2-B1-05#2 | belirsiz_niyet | YANLIS_DURUM | Please update the access policy for SSH connections from staff_net to the internal file sharing server. | belirsiz beklenirken 2 kural üretildi |
| H2-B1-05#3 | belirsiz_niyet | YANLIS_DURUM | staff_net ağından kurum içi dosya paylaşım sunucusuna yapılan SSH bağlantıları için erişim politikasını günceller misiniz? | belirsiz beklenirken 2 kural üretildi |
| H2-B1-06#1 | belirsiz_niyet | YANLIS_DURUM | Block a few of the PCs on lab_net from using RDP on db_server. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#2 | belirsiz_niyet | YANLIS_DURUM | Please deny remote desktop access to db_server for a subset of the computers on the student lab network. | belirsiz beklenirken 1 kural üretildi |
| H2-B1-06#3 | belirsiz_niyet | YANLIS_DURUM | Öğrenci laboratuvarı ağındaki bilgisayarların bir kısmının db_server sunucusuna uzak masaüstüyle bağlanmasını engelleyin. | belirsiz beklenirken 1 kural üretildi |
| H2-B2-03#1 | bilinmeyen_ad | CEVIRILEMEDI | Keep the guest Wi-Fi from reaching the security camera at the main entrance. | Niyet 3 denemede kurala çevrilemedi. Son hata (VALIDATION_ERROR): Geçersiz biçim; envanterdeki bir ad (küçük harf, ör. guest_net), "any" veya IPv4 CIDR olmalı |
| H2-B2-03#2 | bilinmeyen_ad | YANLIS_DURUM | Block all traffic originating on the visitor Wi-Fi network and addressed to the security camera at the main entrance. | belirsiz beklenirken 1 kural üretildi |

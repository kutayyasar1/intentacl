# Deneme alanları

Burada iki araç var. İkisi de JSON dosyası düzenleyip tek komut çalıştırmaya dayanır; ikisi de
kalıcı test vakası eklemez, sadece elle denemeye yarar.

| Dosya | Ne yapar | Sanal makine |
|---|---|---|
| `cakisma-deneme.json` | Kuralları çakışma denetleyicisinden geçirir, sonucu yazdırır | Gerekmez |
| `uygulama-deneme.json` | Kuralları **çakışma denetiminden geçirip** gerçek Ryu'ya uygular ve ağda bırakır | Gerekir |

Kalıcı test vakaları için `datasets/cakisma/` ve `datasets/bagdastirici/` klasörlerini kullanın
(bkz. oradaki README dosyaları).

PowerShell'de içinde nokta geçen `-D` argümanlarını tırnak içine almayı unutmayın (bkz. kök `README.md`).

## 1. Çakışma denetleyicisi — `cakisma-deneme.json`

Dosyaya aktif kuralları, eklenmek istenen (aday) kuralları ve korunan akışları envanterdeki adlarla
(`datasets/envanter.json`) yazın, sonra **proje kökünde**:

```
.\mvnw.cmd -pl backend -am test -Dtest=ConflictPlaygroundTest
```

Çıktıda hangi kuralın hangisiyle, hangi türde ve neden çakıştığı yazılır.

## 2. Kuralları ağa uygulama — `uygulama-deneme.json`

Yazdığınız kuralları önce **çakışma denetiminden** geçirir, engelleyici çakışma yoksa bağdaştırıcı
üzerinden gerçek Ryu'ya uygular ve **silmez**, böylece Mininet'te trafikle deneyebilirsiniz.
`RyuIntegrationTest`'ten farkı budur: o test kendi kurallarını sonunda siler.

Çalışma sırası:

1. Kurallar envanter adlarıyla okunur ve şema/anlam doğrulamasından geçer (YB-08).
2. Modül etkinleştirilir, öncelik 1'deki varsayılan izin kuralı yoksa eklenir.
3. `once_temizle` açıksa IntentACL'in eski kuralları silinir.
4. **Ağda duran kurallar denetleyiciden okunur** ve adaylar bunlara + korunan akışlara karşı
   çakışma denetiminden geçirilir (YB-09, FR-19…FR-25).
5. **Engelleyici çakışma varsa ağa hiçbir kural yazılmaz** (FR-22). Uyarı varsa yazılır, ama
   gerçek sistemde uzmanın açıklama yazması gerekeceği belirtilir (FR-23).
6. Kurallar uygulanır, ağda bırakılır ve Mininet komutları yazdırılır.

Böylece zincirin "kural → çakışma denetimi → ağa uygulama" kısmını uçtan uca elle deneyebilirsiniz.
Eksik olan yalnızca niyeti kurala çeviren LLM katmanı ile onay akışı.

Önce sanal makinede Ryu ve Mininet çalışmalı (bkz. `docs/ryu-deneme-notlari.md` bölüm 2.2 ve 5),
sonra proje kökünde:

```
.\mvnw.cmd -pl backend -am test -Dtest=RyuPlaygroundTest "-Dintentacl.ryu.base-url=http://127.0.0.1:8080"
```

Adres verilmezse araç atlanır, bu yüzden `verify` sanal makine olmadan da çalışır.

Çıktıda şunlar var: ağdaki kuralların uygulamadan önceki ve sonraki listesi, her kuralın denetleyicide
aldığı numara, ve **her trafik örneği için Mininet'te çalıştırılacak komut ile beklenen sonuç**.
Beklenen sonuçlar tek bir kurala değil, kuralların tamamına göre öncelik sırasıyla hesaplanır: büyük
öncelik sayısı önce değerlendirilir, eşleşen ilk kural kararı verir, hiçbiri eşleşmezse öncelik
1'deki varsayılan izin geçerlidir.

### Dosya alanları

| Alan | Anlamı |
|---|---|
| `islem` | `uygula` (öntanımlı), `listele` (**yalnızca ağdaki kuralları göster**, hiçbir şey değiştirmez), `temizle` (IntentACL'in eklediği kuralları sil) |
| `once_temizle` | `true` ise uygulamadan önce eski kurallar silinir. Aynı dosyayı tekrar tekrar çalıştırırken kuralların üst üste binmesini önler |
| `cakisma_denetimi` | Öntanımlı `true`. `false` yaparsanız denetim atlanır ve kurallar doğrudan yazılır — yalnızca deneme amaçlı |
| `kurallar` | Uygulanacak kurallar. Alanlar `cakisma-deneme.json` ile aynı: `oncelik` (2–65533), `eylem` (izin/ret), `kaynak`, `hedef`, `protokol`, `hedef_port`, `gerekce` |
| `korunan_akislar` | İsteğe bağlı. Hiçbir kuralın engellememesi gereken trafik: `ad`, `kaynak`, `hedef`, `protokol`, `hedef_port`. İhlal edilirse **engelleyici** çakışma çıkar |

Çakışma raporunda aday kurallar `c1`, `c2`… , korunan akışlar `k1`, `k2`… , ağda duran kurallar ise
denetleyicideki numaralarıyla (`0000000000000001/6`) görünür.

Öncelik 1'deki varsayılan politika kuralı çakışma denetimine katılmaz: o bir altyapı kuralıdır,
her IntentACL kuralı onu kısmen kapsar ve raporu gürültüye boğardı.

### Engelleyici çakışmayı görmek için

Dosyadaki ikinci kuralın (`c2`) kaynağını `"any"` yapın. O kural artık yönetim ağından web
sunucusuna giden SSH trafiğini de kapsar, yani `korunan_akislar` içindeki akışı ihlal eder:

```
6) [ENGELLEYİCİ] Korunan akış ihlali: c2 ↔ k1
   Aday ret kuralı #c2, korunan akış "Yönetim ağından web sunucusuna SSH" ile kesişiyor;
   uygulanırsa bu trafik engellenir.

→ ENGELLEYİCİ çakışma var: ağa HİÇBİR kural yazılmadı (FR-22).
```

`temizle` işlemi öncelik 1'deki varsayılan politika kuralına dokunmaz; yalnızca öncelik 2 ve üstündeki
kuralları siler.

### Test topolojisinin sınırları

Beklenen sonuçlar `agent/intentacl_topo.py`'deki hostlara göre üretilir:

```
guest1 10.0.3.15   guest2 10.0.3.16   web 10.0.1.10   acct 10.0.2.10   mgmt 10.0.9.10
```

`ping` her hedefte denenebilir, ama TCP denemesi için karşıda dinleyen bir sunucu gerekir ve
topolojide yalnızca `web` (10.0.1.10) yalnızca 80 ve 443 portlarını dinler. Başka bir port ya da
adres için kural uygularsanız araç bunu "Notlar" bölümünde söyler: kural ağa yazılır ve "sonra"
listesinde görünür, ama trafikle sınanamaz.

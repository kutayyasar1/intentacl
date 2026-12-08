# Çakışma denetleyicisi deneme alanı

`cakisma-deneme.json` dosyasına aktif kuralları, eklenmek istenen (aday) kuralları ve korunan akışları
envanterdeki adlarla (`datasets/envanter.json`) yazın, sonra `backend` klasöründe:

```
.\mvnw.cmd test -Dtest=ConflictPlaygroundTest
```

Çıktıda hangi kuralın hangisiyle, hangi türde ve neden çakıştığı yazılır.

Kural alanları: `oncelik` (2–65533), `eylem` (izin/ret), `kaynak`, `hedef` (envanter adı, "any" veya CIDR),
`protokol` (tcp/udp/icmp/any), `hedef_port` (hizmet adı, port, aralık veya "any"; icmp ve any için "any").
`gerekce` alanı burada isteğe bağlıdır.

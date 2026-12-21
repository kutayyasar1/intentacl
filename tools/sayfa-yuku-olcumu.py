"""SRS NFR-PER-05 ve NFR-PER-06 ölçümü (docs/test-kanitlari.md 11. bölüm).

Arayüzün her ekranının sunucudan istediği adresleri, tarayıcı gibi oturum çereziyle ister; önce tek
kullanıcıyla, sonra 5 ve 10 eşzamanlı kullanıcıyla. Bir ekranın istekleri SIRAYLA yapılır (tarayıcı
bunları paralel yapar), yani ölçülen süre gerçek yükleme süresinin üst sınırıdır.

Kullanım (çalışan bir IntentACL'e karşı; parola dosyada durur, komut satırına yazılmaz):
    python -I tools/sayfa-yuku-olcumu.py 8081 yonetici-parolasi.txt
"""
import http.cookiejar, json, statistics, sys, threading, time, urllib.request

BASE = "http://127.0.0.1:%s" % sys.argv[1]
PASSWORD = open(sys.argv[2], encoding="utf-8").read().strip()

def session():
    jar = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    try:
        op.open(BASE + "/api/auth/session").read()
    except urllib.error.HTTPError:
        pass
    xsrf = next((c.value for c in jar if c.name == "XSRF-TOKEN"), "")
    req = urllib.request.Request(BASE + "/api/auth/login", data=json.dumps({"username": "yonetici", "password": PASSWORD}).encode(),
                                 headers={"Content-Type": "application/json", "X-XSRF-TOKEN": xsrf}, method="POST")
    op.open(req).read()
    return op

def first_change_set(op):
    cs = json.loads(op.open(BASE + "/api/change-sets").read())
    items = cs if isinstance(cs, list) else cs.get("items", cs.get("content", []))
    return items[0]["id"]

def pages(cs_id):
    return {
        "Giriş (kabuk)": ["/", "/app.js", "/app.css", "/api/auth/session"],
        "Talepler": ["/api/change-sets"],
        "Onay kuyruğu": ["/api/change-sets?status=PENDING_APPROVAL"],
        "Küme ayrıntısı": ["/api/change-sets/%s" % cs_id, "/api/change-sets/%s/history" % cs_id,
                           "/api/change-sets/%s/controller-calls" % cs_id, "/api/change-sets/%s/verification" % cs_id],
        "Ağ durumu (Ryu'yu okur)": ["/api/network/rules", "/api/network/inventory", "/api/network/inventory/state",
                                    "/api/network/protected-flows"],
        "Denetim kaydı": ["/api/audit?page=0&size=50", "/api/audit/types"],
        "Deneyler": ["/api/experiments"],
        "Kullanıcılar": ["/api/users"],
        "Ayarlar": ["/api/settings"],
    }

def load(op, paths):
    """Sayfanın isteklerini sırayla yapar (tarayıcı paralel yapar; bu kötümser bir ölçümdür)."""
    t = time.perf_counter()
    for p in paths:
        r = op.open(BASE + p)
        r.read()
        assert r.status == 200, (p, r.status)
    return (time.perf_counter() - t) * 1000

def run(users, rounds, cs_id, label):
    results = {name: [] for name in pages(cs_id)}
    lock = threading.Lock()
    ops = [session() for _ in range(users)]
    barrier = threading.Barrier(users)
    def worker(op):
        barrier.wait()
        for _ in range(rounds):
            for name, paths in pages(cs_id).items():
                ms = load(op, paths)
                with lock:
                    results[name].append(ms)
    ts = [threading.Thread(target=worker, args=(op,)) for op in ops]
    start = time.perf_counter()
    [t.start() for t in ts]; [t.join() for t in ts]
    wall = time.perf_counter() - start
    total = sum(len(v) for v in results.values())
    print("\n## %s: %d kullanıcı x %d tur, %d sayfa yüklemesi, %.1f sn" % (label, users, rounds, total, wall))
    print("| Sayfa | İstek | Ortanca ms | p95 ms | En kötü ms |")
    print("|---|---:|---:|---:|---:|")
    allv = []
    for name, v in results.items():
        v.sort(); allv += v
        print("| %s | %d | %.0f | %.0f | %.0f |" % (name, len(pages(cs_id)[name]), statistics.median(v), v[int(len(v) * 0.95) - 1], v[-1]))
    allv.sort()
    print("| **Tümü** | | %.0f | %.0f | %.0f |" % (statistics.median(allv), allv[int(len(allv) * 0.95) - 1], allv[-1]))
    return allv

op = session(); cs = first_change_set(op)
for _ in range(3):  # ısınma
    [load(op, p) for p in pages(cs).values()]
one = run(1, 20, cs, "NFR-PER-05: tek kullanıcı")
five = run(5, 20, cs, "NFR-PER-06: 5 eşzamanlı kullanıcı")
ten = run(10, 10, cs, "Ek: 10 eşzamanlı kullanıcı")

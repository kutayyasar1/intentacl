"""Mininet hostlarında erişim denemeleri yapan HTTP doğrulama ajanı (AR-05)."""

import ipaddress
import json
import subprocess
import threading
import time
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


MAX_BODY = 4096
# Denemeler sırayla yapılır: aynı hosttaki UDP yanıtlayıcıları çakışmaz, süreç sayısı sınırlı kalır.
PROBE_WAIT_SECONDS = 10
READY_SECONDS = 3

# Adres ve port her zaman ayrı argümanlardır. Betikler istek verisiyle oluşturulmaz.
TCP_CLIENT = """
import socket, sys
with socket.socket() as sock:
    sock.settimeout(2)
    try:
        sock.connect((sys.argv[1], int(sys.argv[2])))
    except ConnectionRefusedError:
        sys.exit(10)
    except socket.timeout:
        sys.exit(11)
    except OSError:
        sys.exit(12)
"""

UDP_SERVER = """
import socket, sys
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
    sock.bind((sys.argv[1], int(sys.argv[2])))
    sock.settimeout(5)
    print("hazir", flush=True)
    data, peer = sock.recvfrom(64)
    if peer[0] == sys.argv[3] and data == b"IntentACL":
        sock.sendto(data, peer)
"""

UDP_CLIENT = """
import socket, sys
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
    sock.settimeout(2)
    try:
        sock.connect((sys.argv[1], int(sys.argv[2])))
        sock.send(b"IntentACL")
        if sock.recv(64) != b"IntentACL":
            sys.exit(12)
    except socket.timeout:
        sys.exit(11)
    except OSError:
        sys.exit(12)
"""


class MininetRunner:
    """Komutları ilgili hostun ağ ad alanında kabuk kullanmadan çalıştırır."""

    def __init__(self, net):
        self.net = net

    def _start(self, host, argv):
        return self.net.get(host).popen(argv, shell=False, stdout=subprocess.PIPE,
                                        stderr=subprocess.DEVNULL)

    def run(self, host, argv):
        with self._start(host, argv) as process:
            try:
                output, _ = process.communicate(timeout=6)
            except subprocess.TimeoutExpired:
                process.kill()
                process.communicate()
                raise
            return process.returncode, output.decode("utf-8", errors="replace")

    @contextmanager
    def responder(self, host, argv):
        with self._start(host, argv) as process:
            try:
                # Port bağlanmadan istemciyi başlatmak ilk datagramı kaybettirebilir. Hazır satırı
                # süre sınırıyla beklenir: takılan bir yanıtlayıcı ajanı kilitlemesin.
                line = []
                reader = threading.Thread(target=lambda: line.append(process.stdout.readline()), daemon=True)
                reader.start()
                reader.join(READY_SECONDS)
                if not line or line[0].strip() != b"hazir":
                    raise OSError("UDP yanıtlayıcısı başlatılamadı")
                yield
            finally:
                if process.poll() is None:
                    process.kill()
                process.wait()


def validate(data, hosts):
    """Yalnızca bilinen alanları ve protokole uygun değerleri kabul eder."""
    if not isinstance(data, dict) or data.keys() - {"source", "destination", "protocol", "port"}:
        raise ValueError("Geçersiz deneme alanları")
    source = data.get("source")
    if not isinstance(source, str) or source not in hosts:
        raise ValueError("Kaynak host topolojide yok")
    destination = data.get("destination")
    if not isinstance(destination, str):
        raise ValueError("Hedef bir IPv4 adresi olmalı")
    try:
        address = ipaddress.IPv4Address(destination)
    except ValueError:
        raise ValueError("Geçersiz hedef IPv4 adresi") from None
    if str(address) != destination:
        raise ValueError("Hedef IPv4 adresi standart noktalı biçimde olmalı")
    if destination not in hosts.values():
        # Ajan yalnızca topolojinin kendi hostları arasında deneme yapar
        raise ValueError("Hedef topolojideki bir hostun adresi değil")
    protocol = data.get("protocol")
    port = data.get("port")
    if protocol == "icmp":
        if "port" in data:
            raise ValueError("ICMP için port belirtilemez")
    elif protocol in ("tcp", "udp"):
        if type(port) is not int or not 1 <= port <= 65535:
            raise ValueError("TCP ve UDP için port 1–65535 aralığında bir tam sayı olmalı")
    else:
        raise ValueError("Protokol icmp, tcp veya udp olmalı")
    return source, destination, protocol, port


def probe(data, hosts, runner):
    """Maskesiz host adresleri ve bir komut çalıştırıcı ile erişimi sınar."""
    source, destination, protocol, port = validate(data, hosts)
    start = time.monotonic()

    def result(reachable, detail):
        return {"reachable": reachable, "detail": detail,
                "durationMs": round((time.monotonic() - start) * 1000)}

    if protocol == "icmp":
        code, _ = runner.run(source, ["ping", "-c", "2", "-W", "1", destination])
        if code == 0:
            return result(True, "ICMP yanıtı alındı")
        if code == 1:
            return result(False, "ICMP yanıtı alınamadı")
        # 2 ve ötesi: ping çalışamadı; bu bir gözlem değildir, "erişim yok" sayılmaz
        raise OSError("ping çalıştırılamadı")

    if protocol == "tcp":
        code, _ = runner.run(source, ["python3", "-c", TCP_CLIENT, destination, str(port)])
        if code == 10:
            return result(True, "port kapalı ama ağ erişimi var")
        if code == 0:
            return result(True, "TCP bağlantısı kuruldu")
    else:
        target = next(name for name, ip in hosts.items() if ip == destination)
        server = ["python3", "-c", UDP_SERVER, destination, str(port), hosts[source]]
        with runner.responder(target, server):
            code, _ = runner.run(source, ["python3", "-c", UDP_CLIENT, destination, str(port)])
        if code == 0:
            return result(True, "UDP yankı yanıtı alındı")
    if code == 11:
        return result(False, "Yanıt beklerken zaman aşımına uğrandı")
    # 12: soket hatası (ör. ağ ya da host erişilemez). Güvenlik duvarı paketi düşürünce zaman aşımı olur;
    # başka bir hata ölçüm değildir ve "erişim yok" diye raporlanmaz.
    raise OSError("Deneme betiği hata verdi (çıkış kodu %s)" % code)


def unique_fields(pairs):
    data = dict(pairs)
    if len(data) != len(pairs):
        raise ValueError("Yinelenen JSON alanı")
    return data


class VerificationServer(ThreadingHTTPServer):
    # Topoloji kapatılmadan önce devam eden denemelerin bitmesini bekle.
    daemon_threads = False

    def __init__(self, address, hosts, runner):
        self.hosts = {name: str(ipaddress.IPv4Interface(ip).ip) for name, ip in hosts.items()}
        self.runner = runner
        self.probe_lock = threading.Lock()
        super().__init__(address, RequestHandler)


class RequestHandler(BaseHTTPRequestHandler):
    timeout = 5

    def log_message(self, format, *args):
        # İstemci adresini ve istek içeriğini kaydetme.
        pass

    def respond(self, status, data):
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/health":
            self.respond(200, {"status": "ok"})
        elif self.path == "/hosts":
            self.respond(200, {"hosts": [{"name": name, "ip": ip}
                                         for name, ip in self.server.hosts.items()]})
        else:
            self.respond(404, {"error": "Uç nokta bulunamadı"})

    def do_POST(self):
        if self.path != "/probe":
            self.respond(404, {"error": "Uç nokta bulunamadı"})
            return
        lengths = self.headers.get_all("Content-Length", [])
        length = lengths[0] if len(lengths) == 1 else ""
        if ("Transfer-Encoding" in self.headers or len(length) > 10
                or not length.isascii() or not length.isdigit() or not 0 < int(length) <= MAX_BODY):
            self.respond(400, {"error": "İstek boyutu geçersiz veya sınırı aşıyor"})
            return
        try:
            body = self.rfile.read(int(length))
            if len(body) != int(length):
                raise ValueError("İstek gövdesi eksik")
            data = json.loads(body.decode("utf-8"), object_pairs_hook=unique_fields)
        except (ValueError, RecursionError, TimeoutError):
            self.respond(400, {"error": "Geçerli bir JSON gövdesi gerekli"})
            return
        if not self.server.probe_lock.acquire(timeout=PROBE_WAIT_SECONDS):
            self.respond(503, {"error": "Ajan başka bir deneme yapıyor; daha sonra yeniden deneyin"})
            return
        try:
            result = probe(data, self.server.hosts, self.server.runner)
        except ValueError as exc:
            self.respond(400, {"error": str(exc)})
        except (OSError, subprocess.SubprocessError):
            self.respond(500, {"error": "Erişim denemesi çalıştırılamadı"})
        else:
            self.respond(200, result)
        finally:
            self.server.probe_lock.release()

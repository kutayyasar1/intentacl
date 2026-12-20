"""Doğrulama ajanının Mininet gerektirmeyen birim testleri."""

import json
import socket
import subprocess
import sys
import threading
import unittest
from contextlib import contextmanager
from http.client import HTTPConnection
from unittest.mock import MagicMock, Mock

from dogrulama_ajani import (MAX_BODY, TCP_CLIENT, UDP_CLIENT, UDP_SERVER,
                            MininetRunner, VerificationServer, probe)


HOSTS = {"guest1": "10.0.3.15", "web": "10.0.1.10"}
TCP = {"source": "guest1", "destination": "10.0.1.10", "protocol": "tcp", "port": 443}
UDP = dict(TCP, protocol="udp")
ICMP = {"source": "guest1", "destination": "10.0.1.10", "protocol": "icmp"}


class FakeRunner:
    def __init__(self):
        self.calls = []
        self.code = 0
        self.active = False

    def run(self, host, argv):
        self.calls.append((host, argv))
        return self.code, ""

    @contextmanager
    def responder(self, host, argv):
        self.calls.append((host, argv))
        self.active = True
        try:
            yield
        finally:
            self.active = False


class ProbeTest(unittest.TestCase):
    def setUp(self):
        self.runner = FakeRunner()

    def test_ping_komutu_ve_cikis_kodu(self):
        self.assertTrue(probe(ICMP, HOSTS, self.runner)["reachable"])
        self.assertEqual(self.runner.calls, [("guest1", ["ping", "-c", "2", "-W", "1", "10.0.1.10"])])
        self.runner.code = 1
        self.assertFalse(probe(ICMP, HOSTS, self.runner)["reachable"])
        # ping çalışamadıysa (çıkış kodu 2) bu "erişim yok" değil, hatadır
        self.runner.code = 2
        with self.assertRaises(OSError):
            probe(ICMP, HOSTS, self.runner)

    def test_tcp_baglanti_ret_ve_zaman_asimi(self):
        self.assertTrue(probe(TCP, HOSTS, self.runner)["reachable"])
        self.assertEqual(self.runner.calls, [
            ("guest1", ["python3", "-c", TCP_CLIENT, "10.0.1.10", "443"])])
        self.runner.code = 10
        result = probe(TCP, HOSTS, self.runner)
        self.assertTrue(result["reachable"])
        self.assertEqual(result["detail"], "port kapalı ama ağ erişimi var")
        self.runner.code = 11
        self.assertFalse(probe(TCP, HOSTS, self.runner)["reachable"])
        for code in (12, 1):
            self.runner.code = code
            with self.assertRaises(OSError):
                probe(TCP, HOSTS, self.runner)

    def test_udp_yanitlayicisi_hedefte_baslatilir_ve_kapatilir(self):
        self.assertTrue(probe(UDP, HOSTS, self.runner)["reachable"])
        self.assertEqual(self.runner.calls, [
            ("web", ["python3", "-c", UDP_SERVER, "10.0.1.10", "443", "10.0.3.15"]),
            ("guest1", ["python3", "-c", UDP_CLIENT, "10.0.1.10", "443"])])
        self.assertFalse(self.runner.active)
        self.runner.code = 11
        self.assertFalse(probe(UDP, HOSTS, self.runner)["reachable"])
        self.assertFalse(self.runner.active)

    def test_topoloji_disindaki_hedefe_deneme_yapilmaz(self):
        for data in (dict(UDP, destination="10.0.1.99"), dict(TCP, destination="8.8.8.8"),
                     dict(ICMP, destination="10.0.2.2")):
            with self.subTest(istek=data):
                with self.assertRaises(ValueError):
                    probe(data, HOSTS, self.runner)
        self.assertEqual(self.runner.calls, [])

    def test_kabuk_kullanilmaz_ve_hata_durumunda_yanitlayici_kapatilir(self):
        net = Mock()
        runner = MininetRunner(net)
        server, client = MagicMock(), MagicMock()
        popen = net.get.return_value.popen
        popen.side_effect = [server, client]
        server.__enter__.return_value = server
        client.__enter__.return_value = client
        server.stdout.readline.return_value = b"hazir\n"
        server.poll.return_value = None
        client.communicate.side_effect = OSError("Deneme hatası")
        with self.assertRaises(OSError):
            probe(UDP, HOSTS, runner)
        for call in popen.call_args_list:
            self.assertIs(call.kwargs["shell"], False)
            self.assertIsInstance(call.args[0], list)
        server.kill.assert_called_once()
        server.wait.assert_called_once()

    def test_hazir_olmayan_yanitlayici_beklenmez(self):
        import time
        import dogrulama_ajani
        net = Mock()
        server = MagicMock()
        server.__enter__.return_value = server
        server.stdout.readline.side_effect = lambda: time.sleep(5) or b""
        server.poll.return_value = None
        net.get.return_value.popen.return_value = server
        old = dogrulama_ajani.READY_SECONDS
        dogrulama_ajani.READY_SECONDS = 0.1
        try:
            start = time.monotonic()
            with self.assertRaises(OSError):
                probe(UDP, HOSTS, MininetRunner(net))
            self.assertLess(time.monotonic() - start, 2)
        finally:
            dogrulama_ajani.READY_SECONDS = old
        server.kill.assert_called_once()

    def test_gercek_betiklerle_yerel_udp_yankisi_ve_tcp_baglantisi(self):
        # Mininet yerine alt süreçleri aynı makinede çalıştır.
        net = Mock()
        net.get.return_value.popen.side_effect = lambda argv, **kwargs: subprocess.Popen(
            [sys.executable, *argv[1:]], **kwargs)
        runner = MininetRunner(net)
        ip = "127.0.0.1"
        hosts = {"yerel": ip}
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
            sock.bind((ip, 0))
            port = sock.getsockname()[1]
        data = dict(UDP, source="yerel", destination=ip, port=port)
        self.assertTrue(probe(data, hosts, runner)["reachable"])
        with socket.socket() as listener:
            listener.bind((ip, 0))
            listener.listen()
            data.update(protocol="tcp", port=listener.getsockname()[1])
            self.assertEqual(probe(data, hosts, runner)["detail"], "TCP bağlantısı kuruldu")


class HttpTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        hosts = {name: ip + "/16" for name, ip in HOSTS.items()}
        cls.server = VerificationServer(("127.0.0.1", 0), hosts, FakeRunner())
        cls.thread = threading.Thread(target=cls.server.serve_forever)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.thread.join()
        cls.server.server_close()

    def setUp(self):
        self.server.runner = FakeRunner()

    def request(self, path, body=None, expected=200):
        conn = HTTPConnection(*self.server.server_address, timeout=5)
        try:
            conn.request("GET" if body is None else "POST", path, body,
                         {"Content-Type": "application/json"})
            response = conn.getresponse()
            self.assertEqual(response.status, expected)
            self.assertEqual(response.headers.get_content_type(), "application/json")
            return json.loads(response.read())
        finally:
            conn.close()

    def test_saglik_hostlar_ve_deneme(self):
        self.assertEqual(self.request("/health"), {"status": "ok"})
        self.assertEqual(self.request("/hosts"), {"hosts": [
            {"name": "guest1", "ip": "10.0.3.15"}, {"name": "web", "ip": "10.0.1.10"}]})
        result = self.request("/probe", json.dumps(TCP))
        self.assertTrue(result["reachable"])
        self.assertIn("TCP", result["detail"])
        self.assertIsInstance(result["durationMs"], int)
        self.assertGreaterEqual(result["durationMs"], 0)

    def test_gecersiz_istekler_komut_calistirmaz(self):
        invalid = [
            [], {}, dict(TCP, source="bilinmeyen"), dict(TCP, source=[]),
            dict(TCP, source="guest1;id"), dict(TCP, destination="10.0.1.10 && id"),
            dict(TCP, destination="::1"), dict(TCP, destination=123),
            dict(TCP, destination="10.0.1.256"), dict(TCP, destination="10.0.1.10/32"),
            dict(TCP, destination="10.0.1.11"),
            dict(TCP, protocol="any"), dict(TCP, protocol="tcp;id"),
            dict(ICMP, protocol="tcp"), dict(ICMP, protocol="udp"),
            dict(ICMP, port=None), dict(ICMP, port=80), dict(TCP, extra=True),
            *(dict(TCP, port=p) for p in (0, -1, 65536, None, True, 1.5, "443", "443$(id)")),
        ]
        for data in invalid:
            with self.subTest(istek=data):
                self.assertIn("error", self.request("/probe", json.dumps(data), 400))
        valid = json.dumps(TCP).encode()
        for body in (b"{", b"\xff", valid.ljust(MAX_BODY + 1), b'{"port":1,' + valid[1:]):
            self.assertIn("error", self.request("/probe", body, 400))
        self.assertEqual(self.server.runner.calls, [])

    def test_ayni_anda_tek_deneme(self):
        self.server.probe_lock.acquire()
        try:
            import dogrulama_ajani
            old = dogrulama_ajani.PROBE_WAIT_SECONDS
            dogrulama_ajani.PROBE_WAIT_SECONDS = 0.1
            try:
                self.assertIn("başka bir deneme", self.request("/probe", json.dumps(TCP), 503)["error"])
            finally:
                dogrulama_ajani.PROBE_WAIT_SECONDS = old
        finally:
            self.server.probe_lock.release()
        self.assertEqual(self.server.runner.calls, [])
        self.server.runner.code = 2
        self.assertIn("error", self.request("/probe", json.dumps(ICMP), 500))

#!/usr/bin/env python3
r"""
IntentACL - büyük (kampüs) deneme topolojisi ve doğrulama ajanı

9 OVS anahtarı (1 çekirdek, 2 dağıtım, 6 erişim; ağaç), 30 host, OpenFlow 1.3, uzak denetleyici
(Ryu, 127.0.0.1:6653). Yerleşim ve adresler ``buyuk_topoloji_verisi.py``'dedir; küçük topolojinin
beş hostu aynı ad ve adresle buradadır.

Ryu rest_firewall her anahtarı ayrı yönetir: güvenlik duvarı modülü ve varsayılan izin kuralı her
anahtarda ayrı açılmalıdır. IntentACL bunu ``intentacl.ryu.switch-id=all`` ile kendisi yapar. Modül
açılmadan önce anahtarlar paketleri düşürür; bu yüzden başlangıçta hostlar birbirine ulaşamaz, bu
beklenen bir durumdur.

Çalıştırma (küçük topoloji kapatıldıktan sonra; ``sudo mn -c`` KULLANMAYIN, Ryu'yu da kapatır):
    sudo python3 intentacl_topo_buyuk.py --no-cli
    Ajan varsayılan olarak 0.0.0.0:8000 adresini dinler. Durdurmak için Ctrl+C.
"""

import argparse
import threading

from mininet.net import Mininet
from mininet.node import RemoteController, OVSSwitch
from mininet.cli import CLI
from mininet.log import setLogLevel, info

from buyuk_topoloji_verisi import HOSTS, SWITCHES, host_addresses
from dogrulama_ajani import MininetRunner, VerificationServer


def main():
    parser = argparse.ArgumentParser(description="IntentACL büyük deneme topolojisi ve doğrulama ajanı")
    parser.add_argument("--bind", default="0.0.0.0", help="Ajanın dinleyeceği adres")
    parser.add_argument("--port", type=int, default=8000, help="Ajanın HTTP portu")
    parser.add_argument("--no-cli", action="store_true", help="Mininet kabuğunu başlatma")
    args = parser.parse_args()

    net = Mininet(controller=None, switch=OVSSwitch, autoSetMacs=True)
    net.addController("c0", controller=RemoteController, ip="127.0.0.1", port=6653)

    switches = {name: net.addSwitch(name, protocols="OpenFlow13") for name in SWITCHES}
    for name, parent in SWITCHES.items():
        if parent is not None:
            net.addLink(switches[name], switches[parent])
    for name, (address, switch, _desc) in HOSTS.items():
        net.addLink(net.addHost(name, ip=address), switches[switch])

    net.start()
    web_servers = []
    try:
        web = net.get("web")
        for port in (80, 443):
            with open(f"/tmp/web{port}.log", "w") as log:
                web_servers.append(web.popen(
                    ["python3", "-m", "http.server", str(port), "--bind", "10.0.1.10"],
                    stdout=log, stderr=log))

        with VerificationServer((args.bind, args.port), host_addresses(), MininetRunner(net)) as server:
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            try:
                info(f"\n*** {len(SWITCHES)} anahtar, {len(HOSTS)} host. "
                     f"Doğrulama ajanı hazır: {args.bind}:{server.server_port}\n")
                if args.no_cli:
                    thread.join()
                else:
                    CLI(net)
            except KeyboardInterrupt:
                info("\n*** Doğrulama ajanı durduruluyor\n")
            finally:
                server.shutdown()
                thread.join()
    finally:
        for process in web_servers:
            process.terminate()
            process.wait()
        net.stop()


if __name__ == "__main__":
    setLogLevel("info")
    main()

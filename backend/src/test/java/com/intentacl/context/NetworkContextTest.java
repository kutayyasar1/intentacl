package com.intentacl.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.conflict.ProtectedFlow;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Ağ bağlamının dosyadan okunması (YB-05). */
class NetworkContextTest {

    static final Inventory INVENTORY = NetworkContext.parseInventory("""
            {"nesneler":[{"ad":"guest_net","tur":"alt_ag","deger":"10.0.3.0/24"},
                         {"ad":"web_server","tur":"host","deger":"10.0.1.10","aciklama":"web"},
                         {"ad":"ssh","tur":"hizmet","deger":"tcp/22"}]}""", "deneme");

    @Test
    void loadsTheRepositoryFiles() {
        NetworkContext c = NetworkContext.load(Path.of("../datasets/envanter.json"),
                Path.of("../datasets/korunan-akislar.json"));
        assertThat(c.inventory().find("guest_net")).isPresent();
        assertThat(c.protectedFlows()).isNotEmpty()
                .allSatisfy(f -> assertThat(f.id()).startsWith("k"));
        assertThat(NetworkContext.load(Path.of("../datasets/envanter.json"), null).protectedFlows()).isEmpty();
    }

    @Test
    void flowsResolveNamesServicesAndLiterals() {
        List<ProtectedFlow> flows = NetworkContext.parseFlows("""
                {"akislar":[{"ad":"SSH","kaynak":"guest_net","hedef":"web_server","protokol":"tcp","hedef_port":"ssh"},
                            {"kaynak":"any","hedef":"10.0.2.0/24","protokol":"udp","hedef_port":"53"},
                            {"kaynak":"guest_net","hedef":"web_server"},
                            {"kaynak":"guest_net","hedef":"web_server","hedef_port":"ssh"}]}""", INVENTORY, "deneme");
        assertThat(flows).hasSize(4);
        assertThat(flows.get(3).protocol().irValue()).isEqualTo("tcp");
        assertThat(flows.get(0).source().toString()).isEqualTo("10.0.3.0/24");
        assertThat(flows.get(0).destinationPort().toString()).isEqualTo("22");
        assertThat(flows.get(1).name()).isEqualTo("korunan akış 2");
        assertThat(flows.get(1).destination().toString()).isEqualTo("10.0.2.0/24");
        assertThat(flows.get(2).protocol().irValue()).isEqualTo("any");
        assertThat(INVENTORY.find("web_server").orElseThrow().description()).isEqualTo("web");
        assertThat(INVENTORY.find("guest_net").orElseThrow().description()).isEmpty();
    }

    @Test
    void errorsNameTheFileAndTheProblem() {
        assertThatThrownBy(() -> NetworkContext.load(Path.of("olmayan.json"), null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("olmayan.json");
        assertThatThrownBy(() -> NetworkContext.parseInventory("{bozuk", "e.json"))
                .hasMessageContaining("e.json").hasMessageContaining("JSON");
        assertThatThrownBy(() -> NetworkContext.parseInventory("{\"x\":[]}", "e.json"))
                .hasMessageContaining("\"nesneler\"");
        assertThatThrownBy(() -> NetworkContext.parseInventory("{\"nesneler\":[1]}", "e.json"))
                .hasMessageContaining("nesne olmayan");
        assertThatThrownBy(() -> NetworkContext.parseInventory("{\"nesneler\":[{\"ad\":\"a1\",\"tur\":\"host\"}]}", "e.json"))
                .hasMessageContaining("1. nesne").hasMessageContaining("\"deger\"");
        assertThatThrownBy(() -> NetworkContext.parseInventory("""
                {"nesneler":[{"ad":"aa","tur":"host","deger":"10.0.0.1"},{"ad":"aa","tur":"host","deger":"10.0.0.2"}]}""",
                "e.json")).hasMessageContaining("iki kez");
        assertThatThrownBy(() -> NetworkContext.parseFlows("{\"akislar\":[{\"kaynak\":\"yok_boyle\",\"hedef\":\"any\"}]}",
                INVENTORY, "k.json")).hasMessageContaining("k.json: 1. korunan akış");
        assertThatThrownBy(() -> NetworkContext.parseFlows("{\"akislar\":[{\"kaynak\":\"any\",\"hedef\":\"any\","
                + "\"protokol\":\"udp\",\"hedef_port\":\"ssh\"}]}", INVENTORY, "k.json"))
                .hasMessageContaining("tcp protokolündedir");
    }
}

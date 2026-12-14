package com.intentacl.translation;

import com.intentacl.context.Inventory;
import com.intentacl.context.InventoryObject;
import com.intentacl.context.InventoryObjectType;

import java.util.List;
import java.util.Map;

/**
 * Çeviri testlerinde paylaşılan envanter ve ara temsil örnekleri. Adlar
 * {@code datasets/envanter.json} dosyasındaki adlarla aynıdır.
 */
final class TestFixtures {

    private TestFixtures() {
    }

    static Inventory inventory() {
        return new Inventory(List.of(
                new InventoryObject("guest_net", InventoryObjectType.SUBNET, "10.0.3.0/24",
                        "guest Wi-Fi network used by visitors"),
                new InventoryObject("staff_net", InventoryObjectType.SUBNET, "10.0.4.0/24",
                        "employee office network"),
                new InventoryObject("mgmt_net", InventoryObjectType.SUBNET, "10.0.9.0/24",
                        "IT management network"),
                new InventoryObject("web_server", InventoryObjectType.HOST, "10.0.1.10",
                        "public company website server"),
                new InventoryObject("db_server", InventoryObjectType.HOST, "10.0.1.20",
                        "main database server"),
                new InventoryObject("accounting", InventoryObjectType.HOST, "10.0.2.10",
                        "accounting department server"),
                new InventoryObject("https", InventoryObjectType.SERVICE, "tcp/443", "secure web"),
                new InventoryObject("ssh", InventoryObjectType.SERVICE, "tcp/22", "remote shell"),
                new InventoryObject("http", InventoryObjectType.SERVICE, "tcp/80", "unencrypted web"),
                new InventoryObject("dns", InventoryObjectType.SERVICE, "udp/53", "name resolution")));
    }

    /** Şemaya uyan tek kurallı bir ara temsil. */
    static String validIr() {
        return """
               {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"guest_net",\
               "hedef":"db_server","protokol":"any","hedef_port":"any",\
               "gerekce":"misafir ağının veritabanına erişimi engellenir"}]}""";
    }

    /** Envanterde olmayan ad içeren ara temsil. */
    static String unknownNameIr() {
        return """
               {"durum":"tamam","kurallar":[{"oncelik":1000,"eylem":"ret","kaynak":"olmayan_ag",\
               "hedef":"db_server","protokol":"any","hedef_port":"any","gerekce":"deneme"}]}""";
    }

    /** Aktif kural listesi örneği (silme niyetleri için, SRS FR-14). */
    static List<Map<String, Object>> activeRules() {
        return List.of(Map.of(
                "oncelik", 1100,
                "eylem", "ret",
                "kaynak", "staff_net",
                "hedef", "web_server",
                "protokol", "tcp",
                "hedef_port", "http",
                "gerekce", "personel ağının web sunucusundaki http hizmetine erişimi engellenir"));
    }
}

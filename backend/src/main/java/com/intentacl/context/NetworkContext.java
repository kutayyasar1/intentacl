package com.intentacl.context;

import com.intentacl.conflict.ProtectedFlow;
import com.intentacl.rule.IpPrefix;
import com.intentacl.rule.PortRange;
import com.intentacl.rule.Protocol;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Çeviri ve çakışma denetiminin dayandığı ağ bağlamı (YB-05): envanter ve korunan akışlar.
 *
 * <p>İkisi de JSON dosyasından okunur. Envanter biçimi {@code datasets/envanter.json}, korunan akış
 * biçimi {@code datasets/korunan-akislar.json} dosyasındaki gibidir. Korunan akışlarda kaynak ve
 * hedef envanterdeki bir ad, {@code any} ya da CIDR; port bir hizmet adı, {@code any} ya da sayıdır.
 * Port bir hizmet adıysa protokol yazılmayabilir (hizmetinki alınır); yazılırsa hizmetinkiyle aynı olmalıdır.
 *
 * @param inventory      ağ envanteri
 * @param protectedFlows hiçbir değişikliğin engellememesi gereken trafik (SRS FR-21)
 */
public record NetworkContext(Inventory inventory, List<ProtectedFlow> protectedFlows) {

    private static final ObjectMapper JSON = JsonMapper.builder().build();

    /** Envanteri dosya biçiminde ({@code {"nesneler": [...]}}) yazar; {@link #parseInventory} geri okur. */
    public static String inventoryJson(List<InventoryObject> objects) {
        List<Map<String, String>> list = new ArrayList<>();
        for (InventoryObject o : objects) {
            Map<String, String> m = new java.util.LinkedHashMap<>();
            m.put("ad", o.name());
            m.put("tur", o.type().value());
            m.put("deger", o.value());
            m.put("aciklama", o.description());
            list.add(m);
        }
        return JSON.writeValueAsString(Map.of("nesneler", list));
    }

    public NetworkContext {
        Objects.requireNonNull(inventory, "inventory");
        protectedFlows = List.copyOf(protectedFlows);
    }

    /**
     * Dosyalardan okur.
     *
     * @param flowsFile korunan akış dosyası; {@code null} ise korunan akış yoktur
     * @throws IllegalStateException dosya yoksa ya da biçimi bozuksa; mesaj dosya adını ve sorunu söyler
     */
    public static NetworkContext load(Path inventoryFile, Path flowsFile) {
        Inventory inventory = parseInventory(read(inventoryFile), inventoryFile.toString());
        List<ProtectedFlow> flows = flowsFile == null ? List.of()
                : parseFlows(read(flowsFile), inventory, flowsFile.toString());
        return new NetworkContext(inventory, flows);
    }

    /** Envanter dosyası biçimindeki (ör. {@code datasets/envanter.json}) metni okur. */
    public static Inventory parseInventory(String json, String source) {
        List<InventoryObject> objects = new ArrayList<>();
        int n = 0;
        for (Map<String, Object> m : entries(json, "nesneler", source)) {
            n++;
            try {
                objects.add(new InventoryObject(text(m, "ad"), InventoryObjectType.fromValue(text(m, "tur")),
                        text(m, "deger"), m.get("aciklama") == null ? "" : String.valueOf(m.get("aciklama"))));
            } catch (RuntimeException e) {
                throw new IllegalStateException(source + ": " + n + ". nesne okunamadı: " + e.getMessage(), e);
            }
        }
        try {
            return new Inventory(objects);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(source + ": " + e.getMessage(), e);
        }
    }

    static List<ProtectedFlow> parseFlows(String json, Inventory inventory, String source) {
        List<ProtectedFlow> flows = new ArrayList<>();
        int n = 0;
        for (Map<String, Object> m : entries(json, "akislar", source)) {
            n++;
            try {
                String portText = textOr(m, "hedef_port", "any");
                Optional<ServiceDefinition> service = inventory.resolveService(portText);
                Protocol protocol = Protocol.fromIr(textOr(m, "protokol",
                        service.map(s -> s.protocol().irValue()).orElse("any")));
                if (service.isPresent() && service.get().protocol() != protocol) {
                    // IrValidator'daki kuralın aynısı: "udp" + "ssh" sessizce UDP/22'yi korumasın.
                    throw new IllegalArgumentException("\"" + portText + "\" hizmeti "
                            + service.get().protocol().irValue() + " protokolündedir, \"" + protocol.irValue()
                            + "\" yazılmış");
                }
                PortRange port = service.map(ServiceDefinition::ports).orElseGet(() -> PortRange.parse(portText));
                flows.add(new ProtectedFlow("k" + n, textOr(m, "ad", "korunan akış " + n),
                        address(text(m, "kaynak"), inventory), address(text(m, "hedef"), inventory),
                        protocol, port));
            } catch (RuntimeException e) {
                Object name = m.get("ad");
                throw new IllegalStateException(source + ": " + n + ". korunan akış"
                        + (name == null ? "" : " (“" + name + "”)") + " okunamadı: " + e.getMessage(), e);
            }
        }
        return flows;
    }

    private static IpPrefix address(String text, Inventory inventory) {
        Optional<IpPrefix> named = inventory.resolveAddress(text);
        if (named.isPresent()) {
            return named.get();
        }
        if (InventoryObject.NAME_PATTERN.matcher(text).matches() && !text.equals(InventoryObject.RESERVED_ANY)) {
            throw new IllegalArgumentException(inventory.find(text).isPresent()
                    ? "“" + text + "” bir hizmet, adres olmalı" : "envanterde “" + text + "” adı yok");
        }
        return IpPrefix.parse(text);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> entries(String json, String key, String source) {
        Object root;
        try {
            root = JSON.readValue(json, Object.class);
        } catch (JacksonException e) {
            throw new IllegalStateException(source + ": geçerli bir JSON değil: " + e.getOriginalMessage(), e);
        }
        if (!(root instanceof Map<?, ?> map) || !(map.get(key) instanceof List<?> list)) {
            throw new IllegalStateException(source + ": \"" + key + "\" listesi bulunamadı");
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) {
                throw new IllegalStateException(source + ": \"" + key + "\" listesinde nesne olmayan bir öğe var");
            }
            result.add((Map<String, Object>) m);
        }
        return result;
    }

    private static String text(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v == null) {
            throw new IllegalArgumentException("\"" + key + "\" alanı eksik");
        }
        return String.valueOf(v);
    }

    private static String textOr(Map<String, Object> m, String key, String fallback) {
        Object v = m.get(key);
        return v == null ? fallback : String.valueOf(v);
    }

    static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Dosya okunamadı: " + file.toAbsolutePath().normalize()
                    + " (" + e.getClass().getSimpleName() + ")", e);
        }
    }
}

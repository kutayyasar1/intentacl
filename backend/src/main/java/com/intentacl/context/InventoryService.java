package com.intentacl.context;

import com.intentacl.conflict.ProtectedFlow;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Geçerli ağ bağlamı ve envanterin arayüzden düzenlenmesi (YB-05, UI-08).
 *
 * <p>Açılışta envanter dosyası okunur; veritabanında kaydedilmiş bir sürüm varsa en sonuncusu geçerlidir.
 * Her değişiklik yeni bir sürüm olarak eklenir, eski sürümler kalır. Korunan akışlar envanterdeki adlara
 * dayandığından her değişiklikte yeni envanterle yeniden çözülür: bir akışın kullandığı ad silinir ya da
 * hizmete çevrilirse değişiklik reddedilir.
 *
 * <p>Zaten üretilmiş kümeler etkilenmez: kuralları adreslerle saklanır. Yeni envanter yalnızca bundan
 * sonraki çevirilere ve çakışma denetimlerine uygulanır.
 */
public final class InventoryService implements Supplier<NetworkContext> {

    /** Bir envanterde en fazla nesne sayısı (LLM bağlamı ve arayüz için makul sınır). */
    public static final int MAX_OBJECTS = 500;

    private static final Logger LOG = LoggerFactory.getLogger(InventoryService.class);

    private final String flowsJson;
    private final String flowsSource;
    private final InventoryVersionRepository repository;
    private final Clock clock;
    private volatile State state;

    /** Geçerli envanter: bağlam ve onu üreten sürüm (dosyadan geliyorsa numarası 0). */
    public record State(NetworkContext context, InventoryVersion version) {
    }

    /**
     * @param flowsFile korunan akış dosyası; {@code null} ise korunan akış yoktur
     * @throws IllegalStateException dosyalar okunamazsa ya da kayıtlı son sürüm korunan akışlarla uyuşmazsa
     */
    public InventoryService(Path inventoryFile, Path flowsFile, InventoryVersionRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.flowsJson = flowsFile == null ? null : NetworkContext.read(flowsFile);
        this.flowsSource = flowsFile == null ? null : String.valueOf(flowsFile.getFileName());
        Optional<InventoryVersion> saved = repository.latest();
        if (saved.isPresent()) {
            InventoryVersion v = saved.get();
            try {
                this.state = new State(context(new Inventory(v.objects())), v);
            } catch (IllegalStateException e) {
                // Korunan akış dosyası değişmiş ve kayıtlı envanterle uyuşmuyor: korumayı sessizce kapatma
                throw new IllegalStateException("Veritabanındaki envanter sürümü #" + v.id() + " korunan akışlarla "
                        + "uyuşmuyor: " + e.getMessage() + ". Korunan akış dosyasını düzeltin ya da uygulamayı "
                        + "intentacl.protected-flows-file= (boş) ile açıp envanteri arayüzden düzeltin.", e);
            }
            LOG.info("Envanter veritabanından okundu: sürüm #{} ({} nesne, {} tarafından)", v.id(),
                    v.objects().size(), v.actor());
        } else {
            Inventory inventory = NetworkContext.parseInventory(NetworkContext.read(inventoryFile),
                    inventoryFile.toString());
            InventoryVersion v = new InventoryVersion(0, Instant.EPOCH, "dosya",
                    String.valueOf(inventoryFile.getFileName()), inventory.objects());
            this.state = new State(context(inventory), v);
        }
    }

    /** Sürüm deposu olmadan, yalnızca dosyalardan (testler ve araçlar için). */
    public static InventoryService fromFiles(Path inventoryFile, Path flowsFile) {
        return new InventoryService(inventoryFile, flowsFile, new InMemoryInventoryVersionRepository(),
                Clock.systemUTC());
    }

    @Override
    public NetworkContext get() {
        return state.context();
    }

    public State state() {
        return state;
    }

    /**
     * Envanteri verilen nesnelerle değiştirir.
     *
     * @param baseVersion değişikliğin dayandığı sürüm; geçerli sürüm değilse (başka biri araya girdiyse) ret
     * @return kaydedilen yeni durum
     * @throws InventoryException.Invalid  nesne geçersizse, ad yinelenirse, değişiklik yoksa ya da bir korunan
     *                                     akış yeni envanterle çözülemiyorsa
     * @throws InventoryException.Conflict {@code baseVersion} geçerli sürüm değilse
     */
    public State update(List<InventoryObject> objects, long baseVersion, String actor) {
        return update(objects, baseVersion, actor, proposed -> { });
    }

    /**
     * @param guard yeni bağlam yayımlanmadan önce çağrılır; değişikliği reddetmek için
     *              {@link InventoryException} fırlatır (ör. ağdaki bir kural yeni korunan akışı kesiyorsa)
     */
    public synchronized State update(List<InventoryObject> objects, long baseVersion, String actor,
                                     Consumer<NetworkContext> guard) {
        State current = state;
        if (baseVersion != current.version().id()) {
            throw new InventoryException.Conflict("Envanter siz düzenlerken değişti (sizin sürümünüz #" + baseVersion
                    + ", geçerli sürüm #" + current.version().id() + "). Sayfayı yenileyip yeniden deneyin.");
        }
        if (objects.size() > MAX_OBJECTS) {
            throw new InventoryException.Invalid("Envanterde en fazla " + MAX_OBJECTS + " nesne olabilir ("
                    + objects.size() + " verildi)");
        }
        Inventory inventory;
        try {
            inventory = new Inventory(objects);
        } catch (IllegalArgumentException e) {
            throw new InventoryException.Invalid(e.getMessage());
        }
        String summary = summary(current.context().inventory(), inventory);
        if (summary.isEmpty()) {
            throw new InventoryException.Invalid("Kaydedilecek değişiklik yok.");
        }
        NetworkContext context;
        try {
            context = context(inventory);
        } catch (IllegalStateException e) {
            throw new InventoryException.Invalid("Bu değişiklik korunan akışları bozuyor: " + e.getMessage()
                    + ". Korunan akışın kullandığı ad silinemez ve adres olarak kalmalıdır.");
        }
        guard.accept(context);
        InventoryVersion saved = repository.append(new InventoryVersion(0, clock.instant(), actor, summary,
                inventory.objects()), baseVersion);
        state = new State(context, saved);
        LOG.info("Envanter değişti: sürüm #{} ({}): {}", saved.id(), actor, summary);
        return state;
    }

    private NetworkContext context(Inventory inventory) {
        List<ProtectedFlow> flows = flowsJson == null ? List.of()
                : NetworkContext.parseFlows(flowsJson, inventory, flowsSource);
        return new NetworkContext(inventory, flows);
    }

    /** "eklendi: a, b; silindi: c; değişti: d" biçiminde; fark yoksa boş. */
    static String summary(Inventory before, Inventory after) {
        Map<String, InventoryObject> old = new LinkedHashMap<>();
        before.objects().forEach(o -> old.put(o.name(), o));
        List<String> added = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        for (InventoryObject o : after.objects()) {
            InventoryObject prev = old.remove(o.name());
            if (prev == null) {
                added.add(o.name());
            } else if (!prev.equals(o)) {
                changed.add(o.name());
            }
        }
        List<String> parts = new ArrayList<>();
        if (!added.isEmpty()) {
            parts.add("eklendi: " + String.join(", ", added));
        }
        if (!old.isEmpty()) {
            parts.add("silindi: " + String.join(", ", old.keySet()));
        }
        if (!changed.isEmpty()) {
            parts.add("değişti: " + String.join(", ", changed));
        }
        return String.join("; ", parts);
    }
}

package com.intentacl.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.intentacl.rule.IpPrefix;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Envanterin arayüzden düzenlenmesi (UI-08): sürümler, eşzamanlılık, korunan akışlar. */
class InventoryServiceTest {

    static final Path INVENTORY = Path.of("../datasets/envanter.json");
    static final Path FLOWS = Path.of("../datasets/korunan-akislar.json");
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC);

    final InMemoryInventoryVersionRepository repository = new InMemoryInventoryVersionRepository();
    final InventoryService service = new InventoryService(INVENTORY, FLOWS, repository, CLOCK);

    List<InventoryObject> current() {
        return new ArrayList<>(service.get().inventory().objects());
    }

    static InventoryObject host(String name, String ip) {
        return new InventoryObject(name, InventoryObjectType.HOST, ip, "");
    }

    @Test
    void startsFromTheFileAndEveryChangeIsANewVersion() {
        assertThat(service.state().version().id()).isZero();
        assertThat(service.state().version().actor()).isEqualTo("dosya");
        assertThat(service.get().protectedFlows()).hasSize(3);

        List<InventoryObject> objects = current();
        objects.add(host("printer", "10.0.4.50"));
        InventoryService.State s = service.update(objects, 0, "yonetici");

        assertThat(s.version().id()).isEqualTo(1);
        assertThat(s.version().actor()).isEqualTo("yonetici");
        assertThat(s.version().at()).isEqualTo(CLOCK.instant());
        assertThat(s.version().summary()).isEqualTo("eklendi: printer");
        assertThat(service.get().inventory().resolveAddress("printer")).contains(IpPrefix.parse("10.0.4.50/32"));
        assertThat(service.get().protectedFlows()).hasSize(3);

        // Yeniden açılışta veritabanındaki son sürüm geçerlidir
        InventoryService reopened = new InventoryService(INVENTORY, FLOWS, repository, CLOCK);
        assertThat(reopened.state().version().id()).isEqualTo(1);
        assertThat(reopened.get().inventory().find("printer")).isPresent();
    }

    @Test
    void protectedFlowsFollowTheNewAddresses() {
        List<InventoryObject> objects = current();
        objects.replaceAll(o -> o.name().equals("db_server") ? host("db_server", "10.0.2.99") : o);
        service.update(objects, 0, "yonetici");
        assertThat(service.get().protectedFlows()).anySatisfy(
                f -> assertThat(f.destination()).isEqualTo(IpPrefix.parse("10.0.2.99/32")));
        assertThat(service.state().version().summary()).isEqualTo("değişti: db_server");
    }

    @Test
    void aNameUsedByAProtectedFlowCannotBeRemoved() {
        List<InventoryObject> objects = current();
        objects.removeIf(o -> o.name().equals("mail_server"));
        assertThatThrownBy(() -> service.update(objects, 0, "yonetici"))
                .isInstanceOf(InventoryException.Invalid.class)
                .hasMessage("Bu değişiklik korunan akışları bozuyor: korunan-akislar.json: 3. korunan akış "
                        + "(“Çalışanlardan e-posta sunucusuna”) okunamadı: envanterde “mail_server” adı yok. "
                        + "Korunan akışın kullandığı ad silinemez ve adres olarak kalmalıdır.");
        assertThat(service.state().version().id()).isZero();
        assertThat(repository.latest()).isEmpty();

        // Korunan akış yoksa silinebilir
        InventoryService noFlows = new InventoryService(INVENTORY, null, new InMemoryInventoryVersionRepository(), CLOCK);
        assertThat(noFlows.update(objects, 0, "yonetici").version().summary()).isEqualTo("silindi: mail_server");
    }

    @Test
    void aNameUsedByAProtectedFlowMustStayAnAddress() {
        List<InventoryObject> objects = current();
        objects.replaceAll(o -> o.name().equals("db_server")
                ? new InventoryObject("db_server", InventoryObjectType.SERVICE, "tcp/5432", "") : o);
        assertThatThrownBy(() -> service.update(objects, 0, "yonetici"))
                .isInstanceOf(InventoryException.Invalid.class).hasMessageContaining("“db_server” bir hizmet, adres olmalı");
    }

    @Test
    void aStaleEditIsRejected() {
        List<InventoryObject> mine = current();
        List<InventoryObject> theirs = current();
        theirs.add(host("printer", "10.0.4.50"));
        service.update(theirs, 0, "baska_yonetici");

        mine.add(host("camera", "10.0.4.60"));
        assertThatThrownBy(() -> service.update(mine, 0, "yonetici"))
                .isInstanceOf(InventoryException.Conflict.class).hasMessageContaining("#0").hasMessageContaining("#1");
        assertThat(service.get().inventory().find("camera")).isEmpty();
    }

    @Test
    void invalidOrEmptyChangesAreRejected() {
        assertThatThrownBy(() -> service.update(current(), 0, "yonetici"))
                .isInstanceOf(InventoryException.Invalid.class).hasMessage("Kaydedilecek değişiklik yok.");
        List<InventoryObject> dup = current();
        dup.add(host("web_server", "10.0.1.11"));
        assertThatThrownBy(() -> service.update(dup, 0, "yonetici"))
                .isInstanceOf(InventoryException.Invalid.class).hasMessageContaining("aynı ad");
        List<InventoryObject> many = new ArrayList<>(Collections.nCopies(InventoryService.MAX_OBJECTS + 1,
                host("x1", "10.0.0.1")));
        assertThatThrownBy(() -> service.update(many, 0, "yonetici"))
                .isInstanceOf(InventoryException.Invalid.class).hasMessageContaining("en fazla");
    }

    @Test
    void aGuardCanRejectTheChangeBeforeItIsPublished() {
        List<InventoryObject> objects = current();
        objects.add(host("printer", "10.0.4.50"));
        assertThatThrownBy(() -> service.update(objects, 0, "yonetici", proposed -> {
            assertThat(proposed.inventory().find("printer")).isPresent();
            throw new InventoryException.Invalid("ağdaki kural keser");
        })).hasMessage("ağdaki kural keser");
        assertThat(service.state().version().id()).isZero();
        assertThat(repository.latest()).isEmpty();
    }

    @Test
    void anotherApplicationSharingTheDatabaseCannotBeOverwritten() {
        // İkinci uygulama aynı depoyu kullanır ve önce yazar; ilkinin bellekteki sürümü eskir
        InventoryService other = new InventoryService(INVENTORY, FLOWS, repository, CLOCK);
        List<InventoryObject> theirs = current();
        theirs.add(host("printer", "10.0.4.50"));
        other.update(theirs, 0, "baska_yonetici");
        List<InventoryObject> mine = current();
        mine.add(host("camera", "10.0.4.60"));
        assertThatThrownBy(() -> service.update(mine, 0, "yonetici")).isInstanceOf(InventoryException.Conflict.class)
                .hasMessageContaining("başka bir yerden");
    }

    @Test
    void aSavedVersionThatNoLongerFitsTheProtectedFlowsStopsStartupWithItsNumber() {
        List<InventoryObject> objects = current();
        objects.removeIf(o -> o.name().equals("mail_server"));
        new InventoryService(INVENTORY, null, repository, CLOCK).update(objects, 0, "yonetici");
        assertThatThrownBy(() -> new InventoryService(INVENTORY, FLOWS, repository, CLOCK))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("sürümü #1")
                .hasMessageContaining("mail_server").hasMessageContaining("protected-flows-file");
    }

    @Test
    void summaryListsAddedRemovedAndChangedNames() {
        Inventory before = new Inventory(List.of(host("a1", "10.0.0.1"), host("b1", "10.0.0.2"), host("c1", "10.0.0.3")));
        Inventory after = new Inventory(List.of(host("a1", "10.0.0.1"), host("c1", "10.0.0.9"), host("d1", "10.0.0.4")));
        assertThat(InventoryService.summary(before, after)).isEqualTo("eklendi: d1; silindi: b1; değişti: c1");
        assertThat(InventoryService.summary(before, before)).isEmpty();
        assertThat(InventoryService.fromFiles(INVENTORY, null).get().protectedFlows()).isEmpty();
    }

    @Test
    void memoryRepositoryAppendsOnly() {
        InventoryVersion v = new InventoryVersion(0, CLOCK.instant(), "yonetici", "eklendi: a1",
                List.of(host("a1", "10.0.0.1")));
        InventoryVersion saved = repository.append(v, 0);
        assertThat(saved.id()).isEqualTo(1);
        assertThatThrownBy(() -> repository.append(saved, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.append(v, 0)).isInstanceOf(InventoryException.Conflict.class);
        assertThat(NetworkContext.parseInventory(NetworkContext.inventoryJson(saved.objects()), "test").objects())
                .isEqualTo(saved.objects());
    }
}

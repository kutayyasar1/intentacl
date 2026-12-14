package com.intentacl.translation;

import com.intentacl.context.Inventory;
import com.intentacl.llm.LlmRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * İstem şablonunun içeriği: envanter adları, aktif kurallar, niyet ve yeniden deneme geri bildirimi
 * isteme girmelidir (SDD 5.3, SRS FR-10).
 */
class PromptTemplateTest {

    private final Inventory inventory = TestFixtures.inventory();

    @Test
    @DisplayName("Sistem iletisi şemayı, öncelik anlamını ve belirsizlik yolunu anlatır")
    void systemPromptExplainsContract() {
        String system = PromptTemplate.system();
        assertThat(system)
                .contains("durum").contains("tamam").contains("belirsiz")
                .contains("oncelik").contains("eylem").contains("kaynak").contains("hedef")
                .contains("protokol").contains("hedef_port").contains("gerekce")
                .contains("BÜYÜK değer önce")
                .contains("icmp")
                .contains("soru");
        // Sürüm, belirli bir değere sabitlenmez: istem değiştikçe bu satırı da düzeltmek
        // gerekir ve bu, testi gürültüye çevirir. Denetlenen şey sürümün kaydedilebilir
        // biçimde var olmasıdır; her deneme onu taşır (SRS FR-13) ve deney raporları bu sayede
        // hangi istemle elde edildiği bilinerek karşılaştırılır.
        assertThat(PromptTemplate.VERSION).matches("v\\d+");
    }

    @Test
    @DisplayName("Kullanıcı iletisi envanterdeki adları ve açıklamaları taşır")
    void userPromptListsInventory() {
        String user = PromptTemplate.user("guests should not reach the database", inventory, List.of(), "");

        assertThat(user)
                .contains("guest_net").contains("guest Wi-Fi network used by visitors")
                .contains("web_server").contains("db_server")
                .contains("https").contains("tcp/443")
                .contains("dns").contains("udp/53")
                .contains("guests should not reach the database");
    }

    @Test
    @DisplayName("Aktif kural yoksa bu açıkça yazılır, varsa JSON olarak eklenir (FR-14)")
    void activeRulesAreRendered() {
        assertThat(PromptTemplate.user("istek", inventory, List.of(), "")).contains("(yok)");
        assertThat(PromptTemplate.user("istek", inventory, null, "")).contains("(yok)");

        String withRules = PromptTemplate.user("lift the block", inventory, TestFixtures.activeRules(), "");
        assertThat(withRules)
                .contains("AKTİF KURALLAR")
                .contains("staff_net")
                .contains("1100");
    }

    @Test
    @DisplayName("Yeniden deneme geri bildirimi isteme eklenir (FR-10)")
    void feedbackIsAppended() {
        String feedback = "Önceki yanıtın şema doğrulamasından geçmedi. Hatalar:\n- $.kurallar[0]: hata";
        String user = PromptTemplate.user("istek", inventory, List.of(), feedback);
        assertThat(user).contains("şema doğrulamasından geçmedi").contains("$.kurallar[0]");

        assertThat(PromptTemplate.user("istek", inventory, List.of(), null))
                .doesNotContain("şema doğrulamasından geçmedi");
        assertThat(PromptTemplate.user("istek", inventory, List.of(), "   "))
                .doesNotContain("şema doğrulamasından geçmedi");
    }

    @Test
    @DisplayName("Boş envanterde bölümler yine de yazılır")
    void emptyInventoryStillRendersSections() {
        String user = PromptTemplate.user("istek", Inventory.empty(), List.of(), "");
        assertThat(user).contains("AĞ ENVANTERİ").contains("Adresler").contains("Hizmetler");
    }

    @Test
    @DisplayName("request() iki iletiyi birleştirir, boş niyet reddedilir")
    void requestCombinesMessages() {
        LlmRequest request = PromptTemplate.request("istek metni", inventory, List.of(), "");
        assertThat(request.system()).isEqualTo(PromptTemplate.system());
        assertThat(request.user()).contains("istek metni");

        assertThatThrownBy(() -> PromptTemplate.user("  ", inventory, List.of(), ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("boş");
        assertThatThrownBy(() -> PromptTemplate.user(null, inventory, List.of(), ""))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> PromptTemplate.user("istek", null, List.of(), ""))
                .isInstanceOf(NullPointerException.class);
    }
}

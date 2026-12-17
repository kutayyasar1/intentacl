package com.intentacl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.adapter.ControllerAdapter;
import com.intentacl.llm.LlmProvider;
import com.intentacl.persistence.TestDatabases;
import com.intentacl.workflow.FakeController;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Kimlik doğrulama ve yetkilendirme (YB-03) gerçek güvenlik filtreleriyle: oturum, CSRF, roller,
 * devre dışı bırakma, görevler ayrılığı. LLM ve denetleyici sahtedir; veritabanı gerçek SQLite'tır.
 */
@SpringBootTest(properties = {"intentacl.auth.initial-admin-password=ilk-parola-1",
        "intentacl.store.backup-dir=target/security-test-yedek"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class SecurityIntegrationTest {

    static final String ADD = "{\"durum\":\"tamam\",\"kurallar\":[{\"oncelik\":1000,\"eylem\":\"ret\","
            + "\"kaynak\":\"guest_net\",\"hedef\":\"db_server\",\"protokol\":\"any\",\"hedef_port\":\"any\","
            + "\"gerekce\":\"deneme\"}]}";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        // Her bağlamda (her test yöntemi) yeni bir veritabanı; adres bir kez üretilmeli
        String url = "jdbc:sqlite:target/security-test/" + UUID.randomUUID() + "/intentacl.db" + TestDatabases.OPTIONS;
        registry.add("spring.datasource.url", () -> url);
    }

    @TestConfiguration
    static class Fakes {
        @Bean
        @Primary
        LlmProvider.Scripted fakeLlm() {
            return LlmProvider.scripted();
        }

        @Bean
        @Primary
        ControllerAdapter fakeController() {
            return new FakeController("0000000000000001");
        }
    }

    @Autowired
    WebApplicationContext context;
    @Autowired
    LlmProvider.Scripted llm;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    static String basic(String user, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String user, String password) {
        return request.header(HttpHeaders.AUTHORIZATION, basic(user, password));
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    void createUser(String name, String roles) throws Exception {
        mvc.perform(json(as(post("/api/users"), "yonetici", "ilk-parola-1"),
                "{\"username\":\"" + name + "\",\"password\":\"gizli-parola\",\"roles\":[" + roles + "]}"))
                .andExpect(status().isCreated());
    }

    /** Arayüzün yaptığı gibi: CSRF çerezini al, oturum aç; oturumu ve çerezi döndürür. */
    Login login(String user, String password) throws Exception {
        Cookie csrf = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        MvcResult result = mvc.perform(json(post("/api/auth/login"), "{\"username\":\"" + user + "\",\"password\":\""
                        + password + "\"}").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isOk()).andReturn();
        // Oturum açılınca belirteç yenilenir: eskisi silinir, yenisi aynı yanıtta yazılır
        Cookie fresh = java.util.Arrays.stream(result.getResponse().getCookies())
                .filter(c -> c.getName().equals("XSRF-TOKEN") && !c.getValue().isEmpty()).reduce((a, b) -> b).orElseThrow();
        assertThat(fresh.getValue()).isNotEqualTo(csrf.getValue());
        return new Login((MockHttpSession) result.getRequest().getSession(false), fresh);
    }

    record Login(MockHttpSession session, Cookie csrf) {
        MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder request) {
            return request.session(session).cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
        }
    }

    @Test
    void interfaceIsPublicButTheApiNeedsALogin() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("X-Frame-Options", "DENY"));
        mvc.perform(get("/api/auth/session")).andExpect(status().isOk())
                .andExpect(jsonPath("$.user").value(nullValue()))
                .andExpect(jsonPath("$.separationOfDuties").value(true));
        mvc.perform(get("/api/change-sets")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE))
                .andExpect(jsonPath("$.title").value("Oturum açılmamış"));
        mvc.perform(as(get("/api/change-sets"), "yonetici", "yanlis")).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionLoginNeedsTheCsrfTokenAndCanBeClosed() throws Exception {
        String body = "{\"username\":\"yonetici\",\"password\":\"ilk-parola-1\"}";
        mvc.perform(json(post("/api/auth/login"), body)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Güvenlik belirteci geçersiz"));
        Cookie csrf = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrf).isNotNull();
        assertThat(csrf.isHttpOnly()).isFalse();
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"yonetici\",\"password\":\"yanlis-parola\"}")
                        .cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail", containsString("yanlış")));
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"kimse\",\"password\":\"yanlis-parola\"}")
                        .cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isUnauthorized());

        Login admin = login(" YONETICI ", "ilk-parola-1");
        mvc.perform(get("/api/auth/session").session(admin.session())).andExpect(jsonPath("$.user.username").value("yonetici"))
                .andExpect(jsonPath("$.user.roles[0]").value("YONETICI"))
                .andExpect(jsonPath("$.user.roleLabels[0]").value("Yönetici"));
        mvc.perform(get("/api/change-sets").session(admin.session())).andExpect(status().isOk());
        // Oturumla gelen yazma isteği CSRF belirteci olmadan reddedilir
        mvc.perform(post("/api/admin/backup").session(admin.session())).andExpect(status().isForbidden());
        mvc.perform(admin.apply(post("/api/admin/backup"))).andExpect(status().isOk());

        mvc.perform(admin.apply(post("/api/auth/logout"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/change-sets").session(admin.session())).andExpect(status().isUnauthorized());
    }

    @Test
    void rolesDecideWhoMaySubmitDecideAndManage() throws Exception {
        createUser("ayse", "\"TALEP_EDEN\"");
        createUser("uzman", "\"AG_UZMANI\"");
        mvc.perform(json(as(post("/api/users"), "yonetici", "ilk-parola-1"),
                        "{\"username\":\"x1\",\"password\":\"gizli-parola\",\"roles\":[\"PATRON\"]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail", containsString("PATRON")));

        llm.enqueue(ADD);
        mvc.perform(json(as(post("/api/intents"), "ayse", "gizli-parola"),
                        "{\"text\":\"Misafirler veritabanına erişemesin\",\"submittedBy\":\"sahte\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.submittedBy").value("ayse"));
        mvc.perform(json(as(post("/api/intents"), "uzman", "gizli-parola"), "{\"text\":\"x\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.title").value("İzin yok"));
        mvc.perform(json(as(post("/api/change-sets/1/approve"), "ayse", "gizli-parola"), "{}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(as(post("/api/users"), "uzman", "gizli-parola"), "{}")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/users"), "ayse", "gizli-parola")).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/change-sets/1"), "uzman", "gizli-parola")).andExpect(status().isOk());

        mvc.perform(as(post("/api/change-sets/1/approve"), "uzman", "gizli-parola"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.decision.actor").value("uzman"));
        mvc.perform(as(get("/api/users"), "yonetici", "ilk-parola-1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("ayse"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void separationOfDutiesHoldsForAUserWithBothRoles() throws Exception {
        createUser("ikisi", "\"TALEP_EDEN\",\"AG_UZMANI\"");
        createUser("uzman", "\"AG_UZMANI\"");
        llm.enqueue(ADD);
        mvc.perform(json(as(post("/api/intents"), "ikisi", "gizli-parola"), "{\"text\":\"Misafirler engellensin\"}"))
                .andExpect(status().isCreated());

        mvc.perform(as(post("/api/change-sets/1/approve"), "ikisi", "gizli-parola"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.detail", containsString("Görevler ayrılığı")));
        mvc.perform(json(as(post("/api/change-sets/1/reject"), "uzman", "gizli-parola"), "{\"note\":\"gerek yok\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void disablingAUserEndsTheOpenSessionAndRoleChangesApplyAtOnce() throws Exception {
        createUser("ayse", "\"TALEP_EDEN\"");
        Login ayse = login("ayse", "gizli-parola");
        mvc.perform(ayse.apply(post("/api/change-sets/9/approve"))).andExpect(status().isForbidden());

        mvc.perform(json(as(put("/api/users/ayse/roles"), "yonetici", "ilk-parola-1"),
                "{\"roles\":[\"TALEP_EDEN\",\"AG_UZMANI\"]}")).andExpect(status().isOk());
        mvc.perform(ayse.apply(post("/api/change-sets/9/approve"))).andExpect(status().isNotFound());

        mvc.perform(json(as(put("/api/users/ayse/enabled"), "yonetici", "ilk-parola-1"), "{\"enabled\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(get("/api/change-sets").session(ayse.session())).andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/change-sets"), "ayse", "gizli-parola")).andExpect(status().isUnauthorized());
        mvc.perform(json(as(put("/api/users/ayse/enabled"), "yonetici", "ilk-parola-1"), "{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(as(put("/api/users/yonetici/enabled"), "yonetici", "ilk-parola-1"), "{\"enabled\":false}"))
                .andExpect(status().isConflict());
        mvc.perform(json(as(put("/api/users/kimse/roles"), "yonetici", "ilk-parola-1"), "{\"roles\":[\"YONETICI\"]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void passwordsCanBeChangedAndReset() throws Exception {
        createUser("ayse", "\"TALEP_EDEN\"");
        Login ayse = login("ayse", "gizli-parola");
        mvc.perform(json(ayse.apply(post("/api/auth/password")),
                        "{\"currentPassword\":\"yanlis-parola\",\"newPassword\":\"yeni-parola-1\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(ayse.apply(post("/api/auth/password")),
                        "{\"currentPassword\":\"gizli-parola\",\"newPassword\":\"yeni-parola-1\"}"))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/change-sets"), "ayse", "yeni-parola-1")).andExpect(status().isOk());

        mvc.perform(json(as(put("/api/users/ayse/password"), "yonetici", "ilk-parola-1"),
                "{\"newPassword\":\"sifirlanan-1\"}")).andExpect(status().isOk());
        mvc.perform(as(get("/api/change-sets"), "ayse", "yeni-parola-1")).andExpect(status().isUnauthorized());
        mvc.perform(as(get("/api/change-sets"), "ayse", "sifirlanan-1")).andExpect(status().isOk());
    }

    @Test
    void incompleteRequestsAreRejectedWithoutChangingAnything() throws Exception {
        createUser("ayse", "\"TALEP_EDEN\"");
        Cookie csrf = mvc.perform(get("/api/auth/session")).andReturn().getResponse().getCookie("XSRF-TOKEN");
        mvc.perform(json(post("/api/auth/login"), "{}").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isUnauthorized());

        String admin = "ilk-parola-1";
        mvc.perform(json(as(put("/api/users/ayse/enabled"), "yonetici", admin), "{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(as(put("/api/users/ayse/roles"), "yonetici", admin), "{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(as(put("/api/users/ayse/roles"), "yonetici", admin), "{\"roles\":[null]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(as(put("/api/users/ayse/roles"), "yonetici", admin), "{\"roles\":[\" ag_uzmani \"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.roles[0]").value("AG_UZMANI"));
        mvc.perform(json(as(put("/api/users/kimse/enabled"), "yonetici", admin), "{\"enabled\":false}"))
                .andExpect(status().isNotFound());
        mvc.perform(as(get("/api/users"), "yonetici", admin))
                .andExpect(jsonPath("$[0].enabled").value(true));
    }
}

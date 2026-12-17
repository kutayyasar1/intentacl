package com.intentacl;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.intentacl.persistence.TestDatabases;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class BackendApplicationTests {

	/** Her koşuda boş bir veritabanı; klasörünü uygulama oluşturur (WorkflowConfig). */
	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		// Sağlayıcı her okunuşta çağrılır; adres bir kez üretilmeli
		String url = "jdbc:sqlite:target/context-test/" + UUID.randomUUID() + "/intentacl.db" + TestDatabases.OPTIONS;
		registry.add("spring.datasource.url", () -> url);
	}

	@Autowired
	WebApplicationContext context;

	@Test
	void contextLoads() {
	}

	/** Arayüz (YB-01) arka ucun kendisinden sunulur; ayrı bir sunucu gerekmez. */
	@Test
	void userInterfaceIsServed() throws Exception {
		MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
		mvc.perform(get("/index.html")).andExpect(status().isOk())
				.andExpect(content().string(containsString("<script src=\"app.js\"></script>")));
		// Güncellemeden sonra eski arayüz önbellekten gelmesin (jar içi dosyaların tarihi 1980)
		mvc.perform(get("/app.js")).andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", containsString("no-cache")))
				.andExpect(content().string(containsString("function route()")))
				.andExpect(header().doesNotExist("Last-Modified"));
		// Eski tarihle sorulsa da dosya yeniden gönderilir (304 değil)
		mvc.perform(get("/app.js").header("If-Modified-Since", "Fri, 01 Feb 1980 00:00:00 GMT"))
				.andExpect(status().isOk());
		mvc.perform(get("/app.css")).andExpect(status().isOk());
	}
}

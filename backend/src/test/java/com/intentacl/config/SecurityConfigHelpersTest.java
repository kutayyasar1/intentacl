package com.intentacl.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Denetim kaydı için kullanıcı adını bulan yardımcılar: parola hiçbir zaman okunmaz. */
class SecurityConfigHelpersTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    static MockHttpServletRequest withHeader(String header) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        if (header != null) {
            r.addHeader("Authorization", header);
        }
        return r;
    }

    static String basic(String raw) {
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void basicUserReadsOnlyTheNormalizedName() {
        assertThat(SecurityConfig.basicUser(withHeader(basic(" Ayse :gizli")))).isEqualTo("ayse");
        assertThat(SecurityConfig.basicUser(withHeader("basic " + basic("uzman:x").substring(6)))).isEqualTo("uzman");
        assertThat(SecurityConfig.basicUser(withHeader(null))).isEqualTo("?");
        assertThat(SecurityConfig.basicUser(withHeader("Bearer abc"))).isEqualTo("?");
        assertThat(SecurityConfig.basicUser(withHeader("Basic %%%"))).isEqualTo("?");
        assertThat(SecurityConfig.basicUser(withHeader(basic("ikinoktayok")))).isEqualTo("?");
        assertThat(SecurityConfig.basicUser(withHeader(basic(" :parola")))).isEqualTo("?");
    }

    @Test
    void failureReasonsAreTranslated() {
        assertThat(SecurityConfig.failure(new DisabledException("x"))).isEqualTo("kullanıcı devre dışı");
        assertThat(SecurityConfig.failure(new BadCredentialsException("x"))).isEqualTo("kullanıcı adı ya da parola yanlış");
        assertThat(SecurityConfig.failure(new InsufficientAuthenticationException("x")))
                .isEqualTo("InsufficientAuthenticationException");
    }

    @Test
    void currentUserIgnoresAnonymousAndUnauthenticated() {
        assertThat(SecurityConfig.currentUser()).isEqualTo("?");
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("k", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));
        assertThat(SecurityConfig.currentUser()).isEqualTo("?");
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.unauthenticated("ayse", "x"));
        assertThat(SecurityConfig.currentUser()).isEqualTo("?");
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("ayse", null,
                List.of()));
        assertThat(SecurityConfig.currentUser()).isEqualTo("ayse");
    }
}

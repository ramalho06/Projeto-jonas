package com.example.jonas_project.common.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.web.util.WebUtils;

import java.time.Duration;

public final class SessaoCookie {
    private static final String NOME = "celebra_sessao";

    private SessaoCookie() {
    }

    public static String ler(HttpServletRequest requisicao) {
        Cookie cookie = WebUtils.getCookie(requisicao, NOME);
        return cookie == null ? null : cookie.getValue();
    }

    public static ResponseCookie criar(String token, Duration validade, boolean https) {
        return ResponseCookie.from(NOME, token)
                .httpOnly(true)
                .secure(https)
                .sameSite("Strict")
                .path("/")
                .maxAge(validade)
                .build();
    }
}

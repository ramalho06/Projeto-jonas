package com.example.jonas_project.auth.controller;

import com.example.jonas_project.auth.dto.CadastroRequest;
import com.example.jonas_project.auth.dto.LoginRequest;
import com.example.jonas_project.auth.dto.TokenResponse;
import com.example.jonas_project.usuario.dto.UsuarioResponse;
import com.example.jonas_project.auth.mapper.TokenMapper;
import com.example.jonas_project.usuario.mapper.UsuarioMapper;
import com.example.jonas_project.auth.service.AutenticacaoService;
import com.example.jonas_project.common.security.SessaoCookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
public class AutenticacaoController {
    private final AutenticacaoService autenticacao;

    public AutenticacaoController(AutenticacaoService autenticacao) {
        this.autenticacao = autenticacao;
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrar(@RequestBody CadastroRequest requisicao) {
        return UsuarioMapper.paraResponse(
                autenticacao.cadastrar(requisicao.nome(), requisicao.email(), requisicao.senha()));
    }

    @PostMapping("/login")
    public TokenResponse login(@RequestBody LoginRequest requisicao) {
        return TokenMapper.paraResponse(autenticacao.login(requisicao.email(), requisicao.senha()));
    }

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @GetMapping("/sessao")
    public UsuarioResponse sessaoAtual(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioMapper.paraResponse(autenticacao.buscarAtivo(Long.valueOf(jwt.getSubject())));
    }

    @PostMapping("/sessao")
    public ResponseEntity<Void> iniciarSessao(@RequestBody LoginRequest requisicao, HttpServletRequest http) {
        String token = autenticacao.login(requisicao.email(), requisicao.senha());
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE,
                        SessaoCookie.criar(token, AutenticacaoService.VALIDADE_TOKEN, http.isSecure()).toString())
                .build();
    }

    @DeleteMapping("/sessao")
    public ResponseEntity<Void> encerrarSessao(HttpServletRequest http) {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, SessaoCookie.criar("", Duration.ZERO, http.isSecure()).toString())
                .build();
    }
}

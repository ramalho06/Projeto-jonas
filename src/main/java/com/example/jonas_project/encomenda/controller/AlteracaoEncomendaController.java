package com.example.jonas_project.encomenda.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.encomenda.dto.AnalisarAlteracaoRequest;
import com.example.jonas_project.encomenda.dto.SolicitacaoAlteracaoResponse;
import com.example.jonas_project.encomenda.dto.SolicitarAlteracaoRequest;
import com.example.jonas_project.encomenda.service.AlteracaoEncomendaService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/encomendas/{codigo}/alteracoes")
@CheckProfile(FUNCIONARIO)
public class AlteracaoEncomendaController {
    private final AlteracaoEncomendaService alteracoes;

    public AlteracaoEncomendaController(AlteracaoEncomendaService alteracoes) {
        this.alteracoes = alteracoes;
    }

    @GetMapping
    public List<SolicitacaoAlteracaoResponse> listar(@PathVariable String codigo) {
        return alteracoes.listar(codigo);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoAlteracaoResponse solicitar(@PathVariable String codigo,
                                                  @RequestBody SolicitarAlteracaoRequest requisicao,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return alteracoes.solicitar(codigo, requisicao, Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{id}/autorizacao")
    public SolicitacaoAlteracaoResponse autorizar(@PathVariable String codigo, @PathVariable Long id,
                                                  @RequestBody AnalisarAlteracaoRequest requisicao,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return alteracoes.autorizar(codigo, id, requisicao.justificativa(), Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{id}/rejeicao")
    public SolicitacaoAlteracaoResponse rejeitar(@PathVariable String codigo, @PathVariable Long id,
                                                 @RequestBody AnalisarAlteracaoRequest requisicao,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return alteracoes.rejeitar(codigo, id, requisicao.justificativa(), Long.valueOf(jwt.getSubject()));
    }

    /** O funcionário registra que o cliente concordou com o novo preço ou prazo. */
    @PatchMapping("/{id}/concordancia")
    public SolicitacaoAlteracaoResponse registrarConcordancia(@PathVariable String codigo, @PathVariable Long id) {
        return alteracoes.registrarConcordancia(codigo, id);
    }

    @PatchMapping("/{id}/aplicacao")
    public SolicitacaoAlteracaoResponse aplicar(@PathVariable String codigo, @PathVariable Long id) {
        return alteracoes.aplicar(codigo, id);
    }
}

package com.example.jonas_project.material.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.material.dto.MovimentacaoEstoqueResponse;
import com.example.jonas_project.material.dto.RegistrarMovimentacaoRequest;
import com.example.jonas_project.material.service.MovimentacaoEstoqueService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/materiais/{id}/movimentacoes")
@CheckProfile(FUNCIONARIO)
public class MovimentacaoEstoqueController {
    private final MovimentacaoEstoqueService estoque;

    public MovimentacaoEstoqueController(MovimentacaoEstoqueService estoque) {
        this.estoque = estoque;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentacaoEstoqueResponse registrar(@PathVariable Long id,
                                                 @RequestBody RegistrarMovimentacaoRequest requisicao,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return estoque.registrar(id, requisicao, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping
    public List<MovimentacaoEstoqueResponse> listar(@PathVariable Long id) {
        return estoque.listar(id);
    }
}

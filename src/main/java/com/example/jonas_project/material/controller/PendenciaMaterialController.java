package com.example.jonas_project.material.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.material.dto.PendenciaMaterialResponse;
import com.example.jonas_project.material.service.PendenciaMaterialService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/materiais/pendencias")
@CheckProfile(FUNCIONARIO)
public class PendenciaMaterialController {
    private final PendenciaMaterialService pendencias;

    public PendenciaMaterialController(PendenciaMaterialService pendencias) {
        this.pendencias = pendencias;
    }

    @GetMapping
    public List<PendenciaMaterialResponse> listar() {
        return pendencias.listar();
    }

    @PostMapping("/{id}/baixas")
    public PendenciaMaterialResponse baixar(@PathVariable Long id,
                                            @AuthenticationPrincipal Jwt jwt) {
        return pendencias.baixar(id, Long.valueOf(jwt.getSubject()));
    }
}

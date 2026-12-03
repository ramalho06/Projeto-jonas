package com.example.jonas_project.indicador.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.indicador.dto.IndicadoresResponse;
import com.example.jonas_project.indicador.service.IndicadorService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.ADMINISTRADOR;
import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/indicadores")
@CheckProfile(FUNCIONARIO)
public class IndicadorController {
    private final IndicadorService indicadores;

    public IndicadorController(IndicadorService indicadores) {
        this.indicadores = indicadores;
    }

    /** Os valores em dinheiro só saem para o ADMINISTRADOR; o perfil vem do token já validado. */
    @GetMapping
    public IndicadoresResponse consultar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @AuthenticationPrincipal Jwt jwt) {
        return indicadores.consultar(inicio, fim, ADMINISTRADOR.name().equals(jwt.getClaimAsString("scope")));
    }
}

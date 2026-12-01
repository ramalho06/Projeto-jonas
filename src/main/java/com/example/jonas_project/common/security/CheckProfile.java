package com.example.jonas_project.common.security;

import com.example.jonas_project.usuario.entity.PerfilUsuario;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Restringe o endpoint (ou o controller inteiro) ao perfil informado. ADMINISTRADOR sempre passa.
 * Anotação no método sobrescreve a da classe. Sem permissão: 403; sem token: 401.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAuthority('SCOPE_{value}') or hasAuthority('SCOPE_ADMINISTRADOR')")
public @interface CheckProfile {
    PerfilUsuario value();
}

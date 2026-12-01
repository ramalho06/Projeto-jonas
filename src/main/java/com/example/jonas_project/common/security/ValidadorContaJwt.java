package com.example.jonas_project.common.security;

import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public final class ValidadorContaJwt implements OAuth2TokenValidator<Jwt> {
    private static final OAuth2Error CONTA_INVALIDA = new OAuth2Error(
            OAuth2ErrorCodes.INVALID_TOKEN, "A conta está inativa ou o perfil foi alterado. Faça login novamente.", null);

    private final UsuarioRepository usuarios;

    public ValidadorContaJwt(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Long usuarioId;
        try {
            usuarioId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException erro) {
            return OAuth2TokenValidatorResult.failure(CONTA_INVALIDA);
        }

        boolean contaValida = usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .filter(usuario -> usuario.getPerfil().name().equals(jwt.getClaimAsString("scope")))
                .isPresent();
        return contaValida ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(CONTA_INVALIDA);
    }
}

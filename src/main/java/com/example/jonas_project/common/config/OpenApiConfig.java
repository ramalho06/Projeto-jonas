package com.example.jonas_project.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.csrf.CsrfToken;

/** Botão Authorize do Swagger: cole o token de POST /auth/login e ele vai como Bearer em todas as rotas. */
@Configuration
public class OpenApiConfig {
    private static final String JWT = "jwt";

    static {
        // o Spring injeta o CsrfToken; sem isso o Swagger o mostra como parâmetro obrigatório de GET /auth/csrf
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(CsrfToken.class);
    }

    @Bean
    OpenAPI documentacaoDaApi() {
        return new OpenAPI()
                .info(new Info().title("Celebra API").version("v1")
                        .description("Gestão de encomendas. Faça login em POST /auth/login e use o token em Authorize."))
                .components(new Components().addSecuritySchemes(JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(JWT));
    }
}

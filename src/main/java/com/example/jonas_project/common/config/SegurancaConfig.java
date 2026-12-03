package com.example.jonas_project.common.config;

import com.example.jonas_project.common.security.SessaoCookie;
import com.example.jonas_project.common.security.ValidadorContaJwt;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

@Configuration
@EnableMethodSecurity
public class SegurancaConfig {

    /** Permite o placeholder {value} em meta-anotações de segurança, como @CheckProfile. */
    @Bean
    static AnnotationTemplateExpressionDefaults templateDeAnotacoes() {
        return new AnnotationTemplateExpressionDefaults();
    }

    @Bean
    SecurityFilterChain filtroSeguranca(HttpSecurity http) throws Exception {
        RequestMatcher sessaoWeb = new OrRequestMatcher(pathPattern(HttpMethod.POST, "/auth/sessao"),
                pathPattern(HttpMethod.DELETE, "/auth/sessao"));
        RequestMatcher rotasPublicas = new OrRequestMatcher(sessaoWeb,
                pathPattern(HttpMethod.POST, "/auth/cadastro"), pathPattern(HttpMethod.POST, "/auth/login"),
                pathPattern(HttpMethod.GET, "/auth/csrf"), pathPattern(HttpMethod.GET, "/"),
                pathPattern(HttpMethod.GET, "/index.html"), pathPattern(HttpMethod.GET, "/celebra.css"),
                pathPattern(HttpMethod.GET, "/celebra.js"), pathPattern(HttpMethod.GET, "/estoque.js"),
                // só a documentação é pública; as rotas que ela descreve continuam exigindo o JWT
                pathPattern(HttpMethod.GET, "/swagger-ui.html"), pathPattern(HttpMethod.GET, "/swagger-ui/**"),
                pathPattern(HttpMethod.GET, "/v3/api-docs/**"), pathPattern(HttpMethod.GET, "/v3/api-docs"),
                pathPattern("/error"));
        DefaultBearerTokenResolver bearer = new DefaultBearerTokenResolver();
        CookieCsrfTokenRepository tokensCsrf = new CookieCsrfTokenRepository();
        tokensCsrf.setCookieCustomizer(cookie -> cookie.sameSite("Strict"));

        // O Resource Server isenta Bearer de CSRF por padrão, inclusive se o token vier de um cookie.
        // Este filtro exige CSRF nas rotas de sessão e nas escritas autenticadas por cookie.
        CsrfFilter csrf = new CsrfFilter(tokensCsrf);
        csrf.setRequireCsrfProtectionMatcher(requisicao -> CsrfFilter.DEFAULT_CSRF_MATCHER.matches(requisicao)
                && (sessaoWeb.matches(requisicao) || (!rotasPublicas.matches(requisicao)
                && requisicao.getHeader(HttpHeaders.AUTHORIZATION) == null
                && SessaoCookie.ler(requisicao) != null)));

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .addFilterAt(csrf, CsrfFilter.class)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(rotasPublicas).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(recurso -> recurso
                        .bearerTokenResolver(requisicao -> {
                            if (requisicao.getHeader(HttpHeaders.AUTHORIZATION) != null) {
                                return bearer.resolve(requisicao);
                            }
                            return rotasPublicas.matches(requisicao) ? null : SessaoCookie.ler(requisicao);
                        })
                        .jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    public SecretKey chaveJwt(@Value("${app.jwt.segredo}") String segredo) {
        byte[] bytes = segredo.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.jwt.segredo (JWT_SEGREDO) precisa ter pelo menos 32 bytes para HS256.");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey chaveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chaveJwt));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey chaveJwt, UsuarioRepository usuarios) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(chaveJwt).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), new ValidadorContaJwt(usuarios)));
        return decoder;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}

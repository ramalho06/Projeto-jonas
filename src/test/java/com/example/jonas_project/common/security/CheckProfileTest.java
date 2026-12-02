package com.example.jonas_project.common.security;

import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CheckProfileTest.RotasFuncionario.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import({SegurancaConfig.class, CheckProfileTest.RotasFuncionario.class})
class CheckProfileTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @RestController
    @CheckProfile(PerfilUsuario.FUNCIONARIO)
    static class RotasFuncionario {
        @GetMapping("/teste/funcionario")
        String daClasse() {
            return "ok";
        }

        @GetMapping("/teste/admin")
        @CheckProfile(PerfilUsuario.ADMINISTRADOR)
        String doMetodo() {
            return "ok";
        }
    }

    @Autowired
    MockMvc mvc;

    @Test
    void anotacaoNaClasseLiberaOPerfilEOAdministrador() throws Exception {
        mvc.perform(get("/teste/funcionario").with(perfil("FUNCIONARIO"))).andExpect(status().isOk());
        mvc.perform(get("/teste/funcionario").with(perfil("ADMINISTRADOR"))).andExpect(status().isOk());
        mvc.perform(get("/teste/funcionario").with(perfil("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(get("/teste/funcionario")).andExpect(status().isUnauthorized());
    }

    @Test
    void anotacaoNoMetodoSobrescreveADaClasse() throws Exception {
        mvc.perform(get("/teste/admin").with(perfil("ADMINISTRADOR"))).andExpect(status().isOk());
        mvc.perform(get("/teste/admin").with(perfil("FUNCIONARIO"))).andExpect(status().isForbidden());
    }

    private static RequestPostProcessor perfil(String perfil) {
        return jwt().authorities(new SimpleGrantedAuthority("SCOPE_" + perfil));
    }
}

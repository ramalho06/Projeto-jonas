package com.example.jonas_project.auth.controller;

import com.example.jonas_project.auth.service.AutenticacaoService;
import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AutenticacaoController.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import(SegurancaConfig.class)
class AutenticacaoControllerTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @MockitoBean
    AutenticacaoService autenticacao;

    @Autowired
    MockMvc mvc;

    @Test
    void sessaoAtualExigeLoginEDevolveOPerfil() throws Exception {
        when(autenticacao.buscarAtivo(1L))
                .thenReturn(new Usuario("Ana", "ana@example.com", "{noop}x", PerfilUsuario.ADMINISTRADOR));

        mvc.perform(get("/auth/sessao")).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/sessao").with(jwt().jwt(token -> token.subject("1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("ADMINISTRADOR"));
    }
}

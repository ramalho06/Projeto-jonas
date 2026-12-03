package com.example.jonas_project.indicador.controller;

import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.indicador.service.IndicadorService;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = IndicadorController.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import(SegurancaConfig.class)
class IndicadorControllerTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @MockitoBean
    IndicadorService indicadores;

    @Autowired
    MockMvc mvc;

    @Test
    void funcionarioVeOPainelSemValoresEClienteNaoVe() throws Exception {
        mvc.perform(get("/indicadores").with(perfil("CLIENTE"))).andExpect(status().isForbidden());
        verify(indicadores, never()).consultar(any(), any(), anyBoolean());

        mvc.perform(get("/indicadores").param("inicio", "2031-03-01").param("fim", "2031-03-10")
                .with(perfil("FUNCIONARIO"))).andExpect(status().isOk());
        verify(indicadores).consultar(LocalDate.of(2031, 3, 1), LocalDate.of(2031, 3, 10), false);

        mvc.perform(get("/indicadores").with(perfil("ADMINISTRADOR"))).andExpect(status().isOk());
        verify(indicadores).consultar(null, null, true);
    }

    // o scope é o claim que o login grava e que o controller lê para decidir os valores
    private static RequestPostProcessor perfil(String perfil) {
        return jwt().jwt(token -> token.claim("scope", perfil));
    }
}

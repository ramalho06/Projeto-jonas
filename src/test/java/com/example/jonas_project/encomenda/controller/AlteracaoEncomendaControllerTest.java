package com.example.jonas_project.encomenda.controller;

import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.encomenda.service.AlteracaoEncomendaService;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AlteracaoEncomendaController.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import(SegurancaConfig.class)
class AlteracaoEncomendaControllerTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @MockitoBean
    AlteracaoEncomendaService alteracoes;

    @Autowired
    MockMvc mvc;

    @Test
    void clienteNaoAnalisaAlteracoes() throws Exception {
        mvc.perform(patch("/encomendas/ENC-1/alteracoes/7/autorizacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"justificativa\":\"ok\"}")
                        .with(jwt().authorities(new SimpleGrantedAuthority("SCOPE_CLIENTE"))))
                .andExpect(status().isForbidden());
        verify(alteracoes, never()).autorizar(any(), any(), any(), any());
    }
}

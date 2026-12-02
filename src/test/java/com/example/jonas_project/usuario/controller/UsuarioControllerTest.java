package com.example.jonas_project.usuario.controller;

import com.example.jonas_project.auth.service.AutenticacaoService;
import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import com.example.jonas_project.usuario.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UsuarioController.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import(SegurancaConfig.class)
class UsuarioControllerTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @MockitoBean
    AutenticacaoService autenticacao;

    @MockitoBean
    UsuarioService usuarioService;

    @Autowired
    MockMvc mvc;

    @Test
    void somenteAdministradorCadastraFuncionario() throws Exception {
        when(autenticacao.cadastrarFuncionario(any(), any(), any()))
                .thenReturn(new Usuario("Bia", "bia@example.com", "{noop}x", PerfilUsuario.FUNCIONARIO));

        mvc.perform(cadastro().with(perfil("FUNCIONARIO"))).andExpect(status().isForbidden());
        mvc.perform(cadastro().with(perfil("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(cadastro()).andExpect(status().isUnauthorized());
        verify(autenticacao, never()).cadastrarFuncionario(any(), any(), any());

        mvc.perform(cadastro().with(perfil("ADMINISTRADOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("FUNCIONARIO"));
    }

    @Test
    void somenteAdministradorListaFuncionariosComFiltros() throws Exception {
        when(usuarioService.listarFuncionarios("bi", false))
                .thenReturn(List.of(new Usuario("Bia", "bia@example.com", "{noop}x", PerfilUsuario.FUNCIONARIO)));

        mvc.perform(get("/usuarios/funcionarios").with(perfil("FUNCIONARIO"))).andExpect(status().isForbidden());
        verify(usuarioService, never()).listarFuncionarios(any(), any());

        mvc.perform(get("/usuarios/funcionarios").param("nome", "bi").param("ativo", "false")
                        .with(perfil("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("Bia"))
                .andExpect(jsonPath("$[0].ativo").value(true));
    }

    @Test
    void somenteAdministradorAlteraSituacaoDeFuncionario() throws Exception {
        Usuario inativo = new Usuario("Bia", "bia@example.com", "{noop}x", PerfilUsuario.FUNCIONARIO);
        inativo.desativar();
        when(usuarioService.alterarSituacaoDeFuncionario(7L, false)).thenReturn(inativo);

        mvc.perform(situacao().with(perfil("FUNCIONARIO"))).andExpect(status().isForbidden());
        verify(usuarioService, never()).alterarSituacaoDeFuncionario(any(), any());

        mvc.perform(situacao().with(perfil("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));
    }

    @Test
    void somenteAdministradorEditaFuncionario() throws Exception {
        when(autenticacao.atualizarFuncionario(7L, "Beatriz", "beatriz@example.com"))
                .thenReturn(new Usuario("Beatriz", "beatriz@example.com", "{noop}x", PerfilUsuario.FUNCIONARIO));
        mvc.perform(edicao().with(perfil("FUNCIONARIO"))).andExpect(status().isForbidden());
        verify(autenticacao, never()).atualizarFuncionario(any(), any(), any());

        mvc.perform(edicao().with(perfil("ADMINISTRADOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Beatriz"));
    }

    private static MockHttpServletRequestBuilder edicao() {
        return patch("/usuarios/funcionarios/7").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Beatriz\",\"email\":\"beatriz@example.com\"}");
    }

    private static MockHttpServletRequestBuilder situacao() {
        return patch("/usuarios/funcionarios/7/situacao").contentType(MediaType.APPLICATION_JSON)
                .content("{\"ativo\":false}");
    }

    private static MockHttpServletRequestBuilder cadastro() {
        return post("/usuarios/funcionarios").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Bia\",\"email\":\"bia@example.com\",\"senha\":\"senha-forte\"}");
    }

    private static RequestPostProcessor perfil(String perfil) {
        return jwt().authorities(new SimpleGrantedAuthority("SCOPE_" + perfil));
    }
}

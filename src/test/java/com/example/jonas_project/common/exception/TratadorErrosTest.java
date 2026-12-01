package com.example.jonas_project.common.exception;

import com.example.jonas_project.common.config.SegurancaConfig;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TratadorErrosTest.RotasComErro.class, properties = "app.jwt.segredo=segredo-de-teste-com-mais-de-32-bytes!!")
@Import({SegurancaConfig.class, TratadorErrosTest.RotasComErro.class})
class TratadorErrosTest {
    @MockitoBean
    UsuarioRepository usuarios;

    @RestController
    static class RotasComErro {
        @GetMapping("/teste/dados")
        void dados() {
            throw new DadosInvalidosException("Informe o nome.");
        }

        @GetMapping("/teste/regra")
        void regra() {
            throw new RegraNegocioException("Estoque disponível insuficiente.");
        }

        @GetMapping("/teste/biblioteca")
        void biblioteca() {
            throw new IllegalArgumentException("duplicate element: X");
        }
    }

    @Autowired
    MockMvc mvc;

    @Test
    void excecoesDoDominioViram400E409ComAMensagem() throws Exception {
        mvc.perform(get("/teste/dados").with(jwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Informe o nome."));
        mvc.perform(get("/teste/regra").with(jwt()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Estoque disponível insuficiente."));
    }

    @Test
    void excecaoDeBibliotecaNaoViraErroDoCliente() {
        // não tratada: no MockMvc ela sobe como ServletException; no servidor real vira 500
        assertThrows(ServletException.class, () -> mvc.perform(get("/teste/biblioteca").with(jwt())));
    }
}

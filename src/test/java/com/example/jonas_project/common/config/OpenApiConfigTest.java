package com.example.jonas_project.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiConfigTest {
    @Autowired
    MockMvc mvc;

    @Test
    void documentacaoEPublicaMasAsRotasContinuamProtegidas() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.jwt.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/encomendas'].get").exists())
                .andExpect(jsonPath("$.security[*].jwt").value(hasItem(empty())));
        mvc.perform(get("/v3/api-docs")).andExpect(jsonPath("$.paths['/auth/csrf'].get.parameters").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/encomendas")).andExpect(status().isUnauthorized());
    }
}

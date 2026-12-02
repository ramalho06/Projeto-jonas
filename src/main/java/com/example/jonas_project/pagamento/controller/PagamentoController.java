package com.example.jonas_project.pagamento.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.pagamento.dto.PagamentoResponse;
import com.example.jonas_project.pagamento.dto.RegistrarPagamentoRequest;
import com.example.jonas_project.pagamento.dto.ResumoPagamentosResponse;
import com.example.jonas_project.pagamento.service.PagamentoService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/encomendas/{codigo}/pagamentos")
@CheckProfile(FUNCIONARIO)
public class PagamentoController {
    private final PagamentoService pagamentos;

    public PagamentoController(PagamentoService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PagamentoResponse registrar(@PathVariable String codigo, @RequestBody RegistrarPagamentoRequest requisicao,
                                        @AuthenticationPrincipal Jwt jwt) {
        return pagamentos.registrar(codigo, requisicao, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping
    public ResumoPagamentosResponse consultar(@PathVariable String codigo) {
        return pagamentos.consultar(codigo);
    }
}

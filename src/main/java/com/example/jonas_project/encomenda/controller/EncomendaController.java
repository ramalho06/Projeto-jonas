package com.example.jonas_project.encomenda.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.encomenda.dto.AprovarEncomendaRequest;
import com.example.jonas_project.encomenda.dto.CancelarEncomendaRequest;
import com.example.jonas_project.encomenda.dto.ConfirmarPreparoRequest;
import com.example.jonas_project.encomenda.dto.CriarEncomendaRequest;
import com.example.jonas_project.encomenda.dto.EncomendaResponse;
import com.example.jonas_project.encomenda.dto.EncomendaResumoResponse;
import com.example.jonas_project.encomenda.dto.RegistrarEntregaRequest;
import com.example.jonas_project.encomenda.service.EncomendaService;
import com.example.jonas_project.material.exception.EstoqueInsuficienteException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/encomendas")
@CheckProfile(FUNCIONARIO)
public class EncomendaController {
    private final EncomendaService encomendas;

    public EncomendaController(EncomendaService encomendas) {
        this.encomendas = encomendas;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EncomendaResponse cadastrar(@RequestBody CriarEncomendaRequest requisicao,
                                        @AuthenticationPrincipal Jwt jwt) {
        return encomendas.cadastrar(requisicao, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping
    public List<EncomendaResumoResponse> listar() {
        return encomendas.listar();
    }

    @GetMapping("/{codigo}")
    public EncomendaResponse buscarPorCodigo(@PathVariable String codigo) {
        return encomendas.buscarPorCodigo(codigo);
    }

    @PatchMapping("/{codigo}/aprovacao")
    public EncomendaResponse aprovar(@PathVariable String codigo, @RequestBody AprovarEncomendaRequest requisicao,
                                      @AuthenticationPrincipal Jwt jwt) {
        return encomendas.aprovar(codigo, requisicao, Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{codigo}/preparo")
    public EncomendaResponse confirmarPreparo(@PathVariable String codigo, @RequestBody ConfirmarPreparoRequest requisicao,
                                               @AuthenticationPrincipal Jwt jwt) {
        return encomendas.confirmarPreparo(codigo, requisicao.alteracoesConsultadas(), Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{codigo}/producao")
    public EncomendaResponse iniciarProducao(
            @PathVariable String codigo,
            @RequestParam(defaultValue = "false") boolean confirmarFalta,
            @AuthenticationPrincipal Jwt jwt) {
        return encomendas.iniciarProducao(codigo, Long.valueOf(jwt.getSubject()), confirmarFalta);
    }

    @ExceptionHandler(EstoqueInsuficienteException.class)
    ProblemDetail estoqueInsuficiente(EstoqueInsuficienteException erro) {
        ProblemDetail resposta = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, erro.getMessage());
        resposta.setProperty("codigo", "ESTOQUE_INSUFICIENTE");
        return resposta;
    }

    @PatchMapping("/{codigo}/pronta")
    public EncomendaResponse marcarPronta(@PathVariable String codigo, @AuthenticationPrincipal Jwt jwt) {
        return encomendas.marcarPronta(codigo, Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{codigo}/entrega")
    public EncomendaResponse registrarEntrega(@PathVariable String codigo, @RequestBody RegistrarEntregaRequest requisicao,
                                                @AuthenticationPrincipal Jwt jwt) {
        return encomendas.registrarEntrega(codigo, requisicao.modalidade(), Long.valueOf(jwt.getSubject()));
    }

    @PatchMapping("/{codigo}/cancelamento")
    public EncomendaResponse cancelar(@PathVariable String codigo, @RequestBody CancelarEncomendaRequest requisicao,
                                      @AuthenticationPrincipal Jwt jwt) {
        return encomendas.cancelar(codigo, requisicao.justificativa(), Long.valueOf(jwt.getSubject()));
    }
}

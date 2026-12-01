package com.example.jonas_project.pagamento.service;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.pagamento.dto.PagamentoResponse;
import com.example.jonas_project.pagamento.dto.RegistrarPagamentoRequest;
import com.example.jonas_project.pagamento.dto.ResumoPagamentosResponse;
import com.example.jonas_project.pagamento.entity.Pagamento;
import com.example.jonas_project.pagamento.enums.FormaPagamento;
import com.example.jonas_project.pagamento.mapper.PagamentoMapper;
import com.example.jonas_project.pagamento.repository.PagamentoRepository;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static com.example.jonas_project.common.exception.ValidacaoDominio.decimalComPrecisao;
import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;
import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Service
public class PagamentoService {
    private final PagamentoRepository pagamentos;
    private final EncomendaRepository encomendas;
    private final UsuarioRepository usuarios;

    public PagamentoService(PagamentoRepository pagamentos, EncomendaRepository encomendas, UsuarioRepository usuarios) {
        this.pagamentos = pagamentos;
        this.encomendas = encomendas;
        this.usuarios = usuarios;
    }

    @Transactional
    public PagamentoResponse registrar(String codigo, RegistrarPagamentoRequest requisicao, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
        Usuario autor = usuarios.findById(autorId).filter(Usuario::isAtivo)
                .orElseThrow(() -> new AccessDeniedException("A conta não está ativa."));
        String chave = texto(requisicao.chaveOperacao(), "a chave da operação", 255);
        BigDecimal valor = decimalComPrecisao(requisicao.valor(), 15, 2, "O valor do recebimento");
        FormaPagamento forma = obrigatorio(requisicao.forma(), "a forma de pagamento");

        Pagamento existente = pagamentos.findByEncomendaIdAndChaveOperacao(encomenda.getId(), chave).orElse(null);
        if (existente != null) {
            if (existente.getValor().compareTo(valor) != 0 || existente.getForma() != forma) {
                throw new RegraNegocioException("A chave já foi usada com outros dados de pagamento.");
            }
            return PagamentoMapper.paraResponse(existente);
        }

        switch (encomenda.getStatus()) {
            case APROVADA, EM_PRODUCAO, PRONTA -> {
                Pagamento pagamento = new Pagamento(encomenda, chave, valor, forma, autor,
                        Instant.now(), saldoEmAberto(encomenda));
                return PagamentoMapper.paraResponse(pagamentos.save(pagamento));
            }
            default -> throw new RegraNegocioException("A encomenda não pode receber pagamentos nesse estado.");
        }
    }

    @Transactional(readOnly = true)
    public ResumoPagamentosResponse consultar(String codigo) {
        Encomenda encomenda = encomendas.findByCodigo(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
        List<Pagamento> registros = pagamentos.findByEncomendaIdOrderById(encomenda.getId());
        BigDecimal totalPago = somarPagamentos(registros);
        BigDecimal saldo = encomenda.precoTotal() == null || encomenda.getStatus() == StatusEncomenda.CANCELADA
                ? null : encomenda.precoTotal().subtract(totalPago);
        return new ResumoPagamentosResponse(totalPago, saldo, registros.stream().map(PagamentoMapper::paraResponse).toList());
    }

    public BigDecimal saldoEmAberto(Encomenda encomenda) {
        return encomenda.precoTotal().subtract(somarPagamentos(pagamentos.findByEncomendaIdOrderById(encomenda.getId())));
    }

    private BigDecimal somarPagamentos(List<Pagamento> registros) {
        return registros.stream().map(Pagamento::valorValido).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}

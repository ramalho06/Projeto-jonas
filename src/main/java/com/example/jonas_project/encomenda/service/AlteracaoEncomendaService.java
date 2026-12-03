package com.example.jonas_project.encomenda.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.encomenda.dto.SolicitacaoAlteracaoResponse;
import com.example.jonas_project.encomenda.dto.SolicitarAlteracaoRequest;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.entity.SolicitacaoAlteracao;
import com.example.jonas_project.encomenda.mapper.SolicitacaoAlteracaoMapper;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.pagamento.service.PagamentoService;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;

/** Casos de uso das solicitações de alteração; as regras do fluxo ficam na Encomenda e na SolicitacaoAlteracao. */
@Service
public class AlteracaoEncomendaService {
    private final EncomendaRepository encomendas;
    private final UsuarioRepository usuarios;
    private final PagamentoService pagamentos;

    public AlteracaoEncomendaService(EncomendaRepository encomendas, UsuarioRepository usuarios,
                                     PagamentoService pagamentos) {
        this.encomendas = encomendas;
        this.usuarios = usuarios;
        this.pagamentos = pagamentos;
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoAlteracaoResponse> listar(String codigo) {
        Encomenda encomenda = encomendas.findByCodigo(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
        return encomenda.getSolicitacoes().stream()
                .sorted(Comparator.comparing(SolicitacaoAlteracao::getSolicitadaEm).reversed())
                .map(SolicitacaoAlteracaoMapper::paraResponse).toList();
    }

    @Transactional
    public SolicitacaoAlteracaoResponse solicitar(String codigo, SolicitarAlteracaoRequest requisicao, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        ItemEncomenda item = requisicao.itemId() == null ? null : encomenda.getItens().stream()
                .filter(candidato -> requisicao.itemId().equals(candidato.getId())).findFirst()
                .orElseThrow(() -> new DadosInvalidosException("O item não pertence à encomenda."));
        SolicitacaoAlteracao solicitacao = encomenda.solicitarAlteracao(usuarios.buscarAtivo(autorId),
                obrigatorio(requisicao.canal(), "o canal da solicitação"), Instant.now(), requisicao.precoProposto(),
                requisicao.prazoProposto(), item, requisicao.quantidadeProposta(), requisicao.personalizacaoProposta());
        encomendas.flush(); // a solicitação é gravada em cascata pela encomenda; o flush gera o id da resposta
        return SolicitacaoAlteracaoMapper.paraResponse(solicitacao);
    }

    @Transactional
    public SolicitacaoAlteracaoResponse autorizar(String codigo, Long id, String justificativa, Long autorId) {
        SolicitacaoAlteracao solicitacao = buscar(encomendas.buscarParaAtualizar(codigo), id);
        solicitacao.autorizar(usuarios.buscarAtivo(autorId), justificativa, Instant.now());
        return SolicitacaoAlteracaoMapper.paraResponse(solicitacao);
    }

    @Transactional
    public SolicitacaoAlteracaoResponse rejeitar(String codigo, Long id, String justificativa, Long autorId) {
        SolicitacaoAlteracao solicitacao = buscar(encomendas.buscarParaAtualizar(codigo), id);
        solicitacao.rejeitar(usuarios.buscarAtivo(autorId), justificativa, Instant.now());
        return SolicitacaoAlteracaoMapper.paraResponse(solicitacao);
    }

    @Transactional
    public SolicitacaoAlteracaoResponse registrarConcordancia(String codigo, Long id) {
        SolicitacaoAlteracao solicitacao = buscar(encomendas.buscarParaAtualizar(codigo), id);
        solicitacao.confirmarConcordancia(Instant.now());
        return SolicitacaoAlteracaoMapper.paraResponse(solicitacao);
    }

    /** O total pago vem dos pagamentos: o novo preço não pode ficar abaixo do que o cliente já pagou. */
    @Transactional
    public SolicitacaoAlteracaoResponse aplicar(String codigo, Long id) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        SolicitacaoAlteracao solicitacao = buscar(encomenda, id);
        encomenda.aplicarAlteracao(solicitacao, Instant.now(), pagamentos.totalPago(encomenda));
        return SolicitacaoAlteracaoMapper.paraResponse(solicitacao);
    }

    private static SolicitacaoAlteracao buscar(Encomenda encomenda, Long id) {
        return encomenda.getSolicitacoes().stream().filter(solicitacao -> solicitacao.getId().equals(id)).findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Solicitação de alteração não encontrada."));
    }
}

package com.example.jonas_project.encomenda.service;

import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.cliente.service.ClienteService;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.encomenda.dto.AprovarEncomendaRequest;
import com.example.jonas_project.encomenda.dto.CriarEncomendaRequest;
import com.example.jonas_project.encomenda.dto.EncomendaResponse;
import com.example.jonas_project.encomenda.dto.EncomendaResumoResponse;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.enums.ModalidadeEntrega;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.mapper.EncomendaMapper;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.pagamento.service.PagamentoService;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;
import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Service
public class EncomendaService {
    private final EncomendaRepository encomendas;
    private final ClienteService clientes;
    private final UsuarioRepository usuarios;
    private final PagamentoService pagamentos;

    public EncomendaService(EncomendaRepository encomendas, ClienteService clientes, UsuarioRepository usuarios,
                            PagamentoService pagamentos) {
        this.encomendas = encomendas;
        this.clientes = clientes;
        this.usuarios = usuarios;
        this.pagamentos = pagamentos;
    }

    @Transactional
    public EncomendaResponse cadastrar(CriarEncomendaRequest requisicao, Long responsavelId) {
        if (requisicao.itens() == null || requisicao.itens().isEmpty()) {
            throw new DadosInvalidosException("Informe pelo menos um item da encomenda.");
        }

        Cliente cliente = clientes.buscarPorId(obrigatorio(requisicao.clienteId(), "o cliente"));
        Usuario responsavel = buscarUsuarioAtivo(responsavelId);
        List<ItemEncomenda> itens = requisicao.itens().stream().map(this::criarItem).toList();
        Encomenda encomenda = new Encomenda("ENC-" + UUID.randomUUID(), cliente, responsavel,
                obrigatorio(requisicao.canalOrigem(), "o canal de origem"),
                obrigatorio(requisicao.dataSolicitada(), "a data solicitada"), Instant.now(), itens.getFirst());
        itens.subList(1, itens.size()).forEach(encomenda::adicionarItem);

        return EncomendaMapper.paraResponse(encomendas.save(encomenda));
    }

    @Transactional(readOnly = true)
    public List<EncomendaResumoResponse> listar() {
        return encomendas.findAllByOrderByIdDesc().stream().map(EncomendaMapper::paraResumo).toList();
    }

    @Transactional(readOnly = true)
    public EncomendaResponse buscarPorCodigo(String codigo) {
        return EncomendaMapper.paraResponse(encomendas.findByCodigo(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada.")));
    }

    @Transactional
    public EncomendaResponse aprovar(String codigo, AprovarEncomendaRequest requisicao, Long autorId) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        encomenda.aprovar(requisicao.precoBruto(), requisicao.desconto(),
                obrigatorio(requisicao.prazoPrometido(), "o prazo prometido"),
                obrigatorio(requisicao.inicioPlanejadoEm(), "o início planejado"),
                obrigatorio(requisicao.limiteAlteracao(), "o limite para alterações"),
                buscarUsuarioAtivo(autorId), Instant.now());
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse confirmarPreparo(String codigo, Integer alteracoesConsultadas, Long autorId) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        Usuario autor = buscarUsuarioAtivo(autorId);
        Instant agora = Instant.now();
        encomenda.confirmarCiencia(obrigatorio(alteracoesConsultadas, "o número de alterações consultadas"), autor, agora);
        encomenda.conferirMateriais(autor, agora);
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse iniciarProducao(String codigo) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        encomenda.iniciarProducao(Instant.now());
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse marcarPronta(String codigo) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        encomenda.marcarPronta();
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse registrarEntrega(String codigo, ModalidadeEntrega modalidade, Long autorId) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        if (encomenda.getStatus() != StatusEncomenda.PRONTA) {
            throw new RegraNegocioException("A encomenda precisa estar pronta para registrar a entrega.");
        }
        encomenda.registrarEntrega(buscarUsuarioAtivo(autorId), Instant.now(),
                obrigatorio(modalidade, "a modalidade de entrega"), pagamentos.saldoEmAberto(encomenda));
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse cancelar(String codigo, String justificativa, Long autorId) {
        Encomenda encomenda = buscarParaAtualizar(codigo);
        if (encomenda.getStatus() == StatusEncomenda.PENDENTE) {
            throw new RegraNegocioException("A encomenda precisa ter sido aprovada para cancelar.");
        }
        encomenda.cancelar(buscarUsuarioAtivo(autorId), justificativa, Instant.now());
        return EncomendaMapper.paraResponse(encomenda);
    }

    private Encomenda buscarParaAtualizar(String codigo) {
        return encomendas.buscarParaAtualizar(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
    }

    private Usuario buscarUsuarioAtivo(Long id) {
        return usuarios.findById(id).filter(Usuario::isAtivo)
                .orElseThrow(() -> new AccessDeniedException("A conta não está ativa."));
    }

    private ItemEncomenda criarItem(CriarEncomendaRequest.Item dados) {
        obrigatorio(dados, "os dados do item");
        return new ItemEncomenda(texto(dados.tipoProduto(), "o tipo do produto", 255),
                dados.quantidade(), dados.personalizacao(), List.of());
    }
}

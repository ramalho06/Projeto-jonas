package com.example.jonas_project.encomenda.service;

import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.cliente.service.ClienteService;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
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
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.entity.MaterialNecessario;
import com.example.jonas_project.material.service.EstoqueEncomendaService;
import com.example.jonas_project.material.service.MaterialService;
import com.example.jonas_project.pagamento.service.PagamentoService;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;
import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Service
public class EncomendaService {
    private final EncomendaRepository encomendas;
    private final ClienteService clientes;
    private final UsuarioRepository usuarios;
    private final PagamentoService pagamentos;
    private final MaterialService materiais;
    private final EstoqueEncomendaService estoque;

    public EncomendaService(EncomendaRepository encomendas, ClienteService clientes,
                            UsuarioRepository usuarios, PagamentoService pagamentos,
                            MaterialService materiais, EstoqueEncomendaService estoque) {
        this.encomendas = encomendas;
        this.clientes = clientes;
        this.usuarios = usuarios;
        this.pagamentos = pagamentos;
        this.materiais = materiais;
        this.estoque = estoque;
    }

    @Transactional
    public EncomendaResponse cadastrar(CriarEncomendaRequest requisicao, Long autorId) {
        if (requisicao.itens() == null || requisicao.itens().isEmpty()) {
            throw new DadosInvalidosException("Informe pelo menos um item da encomenda.");
        }

        Cliente cliente = clientes.buscarPorId(obrigatorio(requisicao.clienteId(), "o cliente"));
        Usuario autor = usuarios.buscarAtivo(autorId);
        List<Long> idsMateriais = requisicao.itens().stream()
                .map(item -> obrigatorio(item, "os dados do item"))
                .map(item -> obrigatorio(item.materialId(), "o material do item"))
                .distinct()
                .toList();

        Map<Long, Material> materiaisPorId = materiais.buscarParaVinculo(idsMateriais);
        List<ItemEncomenda> itens = requisicao.itens().stream()
                .map(item -> criarItem(item, materiaisPorId.get(item.materialId())))
                .toList();
        Encomenda encomenda = new Encomenda("ENC-" + UUID.randomUUID(), cliente, autor,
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
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        encomenda.aprovar(requisicao.precoBruto(), requisicao.desconto(),
                obrigatorio(requisicao.prazoPrometido(), "o prazo prometido"),
                obrigatorio(requisicao.inicioPlanejadoEm(), "o início planejado"),
                obrigatorio(requisicao.limiteAlteracao(), "o limite para alterações"),
                usuarios.buscarAtivo(autorId), Instant.now());
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse confirmarPreparo(String codigo, Integer alteracoesConsultadas, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        Usuario autor = usuarios.buscarAtivo(autorId);
        Instant agora = Instant.now();
        encomenda.confirmarCiencia(obrigatorio(alteracoesConsultadas, "o número de alterações consultadas"), autor, agora);
        encomenda.conferirMateriais(autor, agora);
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse iniciarProducao(String codigo, Long autorId, boolean confirmarFalta) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        Usuario autor = usuarios.buscarAtivo(autorId);
        Instant agora = Instant.now();

        encomenda.iniciarProducao(autor, agora);
        estoque.baixarParaProducao(encomenda, autor, agora, confirmarFalta);
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse marcarPronta(String codigo, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        encomenda.marcarPronta(usuarios.buscarAtivo(autorId), Instant.now());
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse registrarEntrega(String codigo, ModalidadeEntrega modalidade, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        encomenda.registrarEntrega(usuarios.buscarAtivo(autorId), Instant.now(),
                obrigatorio(modalidade, "a modalidade de entrega"), pagamentos.totalPago(encomenda));
        return EncomendaMapper.paraResponse(encomenda);
    }

    @Transactional
    public EncomendaResponse cancelar(String codigo, String justificativa, Long autorId) {
        Encomenda encomenda = encomendas.buscarParaAtualizar(codigo);
        Usuario autor = usuarios.buscarAtivo(autorId);
        Instant agora = Instant.now();
        boolean devolverBaixas = encomenda.getStatus() == StatusEncomenda.EM_PRODUCAO;

        encomenda.cancelar(autor, justificativa, agora);
        estoque.encerrarNoCancelamento(encomenda, autor, agora, devolverBaixas);
        return EncomendaMapper.paraResponse(encomenda);
    }

    private ItemEncomenda criarItem(CriarEncomendaRequest.Item dados, Material material) {
        return new ItemEncomenda(
                texto(dados.tipoProduto(), "o tipo do produto", 255),
                dados.quantidade(),
                dados.personalizacao(),
                List.of(new MaterialNecessario(material, BigDecimal.ONE))
        );
    }
}

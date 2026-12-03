package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.ValidacaoDominio;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.ModalidadeEntrega;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.enums.StatusSolicitacaoAlteracao;
import com.example.jonas_project.encomenda.enums.TipoEventoEncomenda;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.cliente.entity.Cliente;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.example.jonas_project.common.exception.ValidacaoDominio.decimalComPrecisao;
import static com.example.jonas_project.common.exception.ValidacaoDominio.decimalNaoNegativo;
import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Entity
@Table(name = "encomendas")
public class Encomenda {
    private static final ZoneId FUSO_DA_OPERACAO = ZoneId.of("America/Fortaleza");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cadastrada_por_id", nullable = false)
    private Usuario cadastradaPor;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal_origem", nullable = false)
    private CanalOrigem canalOrigem;

    @Column(name = "data_solicitada", nullable = false)
    private LocalDate dataSolicitada;

    @Column(name = "cadastrada_em", nullable = false)
    private Instant cadastradaEm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusEncomenda status = StatusEncomenda.PENDENTE;

    @Column(name = "motivo_reprovacao", columnDefinition = "text")
    private String motivoReprovacao;

    @Column(name = "motivo_cancelamento", columnDefinition = "text")
    private String motivoCancelamento;

    @Column(name = "preco_bruto", precision = 15, scale = 2)
    private BigDecimal precoBruto;

    @Column(precision = 15, scale = 2)
    private BigDecimal desconto;

    @Column(name = "prazo_prometido")
    private LocalDate prazoPrometido;

    @Column(name = "inicio_planejado_em")
    private LocalDate inicioPlanejadoEm;

    @Column(name = "limite_alteracao")
    private LocalDate limiteAlteracao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "aprovada_por_id")
    private Usuario aprovadaPor;

    @Column(name = "aprovada_em")
    private Instant aprovadaEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ciencia_por_id")
    private Usuario cienciaPor;

    @Column(name = "ciencia_em")
    private Instant cienciaEm;

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.PERSIST)
    @OrderBy("ordem ASC")
    private List<ItemEncomenda> itens = new ArrayList<>();

    @Column(name = "numero_alteracoes", nullable = false)
    private int numeroAlteracoes;

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.PERSIST)
    @OrderBy("ocorridaEm ASC, id ASC")
    private List<HistoricoEncomenda> historico = new ArrayList<>();

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.PERSIST)
    private List<SolicitacaoAlteracao> solicitacoes = new ArrayList<>();

    @OneToMany(mappedBy = "encomenda", cascade = CascadeType.PERSIST)
    private List<ImpedimentoProducao> impedimentos = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "materiais_conferidos_por_id")
    private Usuario materiaisConferidosPor;

    @Column(name = "materiais_conferidos_em")
    private Instant materiaisConferidosEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entrega_registrada_por_id")
    private Usuario entregaRegistradaPor;

    @Column(name = "entregue_em")
    private Instant entregueEm;

    @Enumerated(EnumType.STRING)
    @Column(name = "modalidade_entrega")
    private ModalidadeEntrega modalidadeEntrega;

    @Version
    private long revisao;

    protected Encomenda() {
    }

    public Encomenda(String codigo, Cliente cliente, Usuario cadastradaPor, CanalOrigem canalOrigem,
                     LocalDate dataSolicitada, Instant cadastradaEm, ItemEncomenda primeiroItem) {
        this.codigo = texto(codigo, "o código da encomenda");
        this.cliente = Objects.requireNonNull(cliente, "Informe o cliente da encomenda.");
        this.cadastradaPor = Objects.requireNonNull(cadastradaPor, "Informe quem cadastrou a encomenda.");
        this.canalOrigem = Objects.requireNonNull(canalOrigem, "Informe o canal de origem.");
        this.cadastradaEm = Objects.requireNonNull(cadastradaEm, "Informe o instante do cadastro.");
        this.dataSolicitada = Objects.requireNonNull(dataSolicitada, "Informe a data solicitada.");
        exigirDataAtualOuFutura(dataSolicitada, dataDaOperacao(cadastradaEm), "A data solicitada");
        adicionarItem(primeiroItem);
        registrarStatus(TipoEventoEncomenda.CADASTRADA, cadastradaPor, cadastradaEm, null);
    }

    public void adicionarItem(ItemEncomenda item) {
        exigirStatus(StatusEncomenda.PENDENTE);
        Objects.requireNonNull(item).vincular(this, itens.size());
        itens.add(item);
    }

    public void alterarItem(ItemEncomenda item, ItemEncomenda novosDados) {
        exigirStatus(StatusEncomenda.PENDENTE);
        exigirItemDaEncomenda(Objects.requireNonNull(item));
        item.alterar(Objects.requireNonNull(novosDados));
    }

    public void aprovar(BigDecimal precoBruto, BigDecimal desconto, LocalDate prazoPrometido,
                        LocalDate inicioPlanejadoEm, LocalDate limiteAlteracao, Usuario autor, Instant quando) {
        exigirStatus(StatusEncomenda.PENDENTE);
        Objects.requireNonNull(autor, "Informe quem aprovou a encomenda.");
        Objects.requireNonNull(quando);
        if (quando.isBefore(cadastradaEm)) {
            throw new DadosInvalidosException("A aprovação não pode anteceder o cadastro.");
        }
        definirPlanejamento(precoBruto, desconto, prazoPrometido, inicioPlanejadoEm, limiteAlteracao, quando);
        aprovadaPor = autor;
        aprovadaEm = quando;
        status = StatusEncomenda.APROVADA;
        registrarStatus(TipoEventoEncomenda.STATUS_ALTERADO, autor, quando, StatusEncomenda.PENDENTE);
    }

    public void reprovar(Usuario autor, String justificativa, Instant quando) {
        exigirStatus(StatusEncomenda.PENDENTE);
        Objects.requireNonNull(autor, "Informe quem reprovou a encomenda.");
        Objects.requireNonNull(quando, "Informe quando a encomenda foi reprovada.");
        motivoReprovacao = texto(justificativa, "a justificativa da reprovação");
        status = StatusEncomenda.REPROVADA;
        registrarStatus(TipoEventoEncomenda.STATUS_ALTERADO, autor, quando, StatusEncomenda.PENDENTE);
    }

    public SolicitacaoAlteracao solicitarAlteracao(Usuario autor, CanalOrigem canal, Instant quando,
                                                  BigDecimal precoProposto, LocalDate prazoProposto,
                                                  ItemEncomenda item, Integer quantidadeProposta,
                                                  String personalizacaoProposta) {
        exigirStatus(StatusEncomenda.APROVADA);
        Objects.requireNonNull(quando);
        if (quando.isBefore(aprovadaEm) || passouDoLimiteDeAlteracao(quando)) {
            throw new RegraNegocioException("A solicitação está fora do prazo de alteração.");
        }
        if (prazoProposto != null) {
            exigirDataAtualOuFutura(prazoProposto, dataDaOperacao(quando), "O prazo proposto");
        }
        if (item != null) {
            exigirItemDaEncomenda(item);
        }
        SolicitacaoAlteracao solicitacao = new SolicitacaoAlteracao(this, autor, canal, quando,
                precoProposto, prazoProposto, item, quantidadeProposta, personalizacaoProposta);
        solicitacoes.add(solicitacao);
        return solicitacao;
    }

    public void aplicarAlteracao(SolicitacaoAlteracao solicitacao, Instant quando, BigDecimal totalPago) {
        exigirStatus(StatusEncomenda.APROVADA);
        if (!mesmaEncomenda(solicitacao.getEncomenda())) {
            throw new DadosInvalidosException("A solicitação pertence a outra encomenda.");
        }
        solicitacao.exigirAplicavel(quando);
        LocalDate prazoProposto = solicitacao.getPrazoProposto();
        if (prazoProposto != null && prazoProposto.isBefore(dataDaOperacao(quando))) {
            throw new RegraNegocioException("O prazo proposto já passou.");
        }
        BigDecimal novoPreco = Objects.requireNonNullElse(solicitacao.getPrecoProposto(), precoTotal());
        if (novoPreco.compareTo(decimalNaoNegativo(totalPago, 2, "O total pago")) < 0) {
            throw new RegraNegocioException("Concilie os recebimentos antes de aplicar o novo preço.");
        }

        ItemEncomenda item = solicitacao.getItem();
        Map<String, Object> antes = fotografiaDaAlteracao(item);
        precoBruto = novoPreco.add(desconto);
        prazoPrometido = Objects.requireNonNullElse(prazoProposto, prazoPrometido);
        if (item != null) {
            item.aplicarAlteracao(solicitacao.getQuantidadeProposta(), solicitacao.getPersonalizacaoProposta());
        }
        aprovadaPor = solicitacao.getAnalisadaPor();
        aprovadaEm = quando;
        numeroAlteracoes++;
        solicitacao.marcarAplicada();
        cienciaPor = null;
        cienciaEm = null;
        materiaisConferidosPor = null;
        materiaisConferidosEm = null;

        Map<String, Object> depois = fotografiaDaAlteracao(item);
        Map<String, Object> anteriores = new LinkedHashMap<>();
        Map<String, Object> novos = new LinkedHashMap<>();
        for (String campo : depois.keySet()) {
            // "item" identifica qual item mudou, então fica mesmo sem ter mudado
            if (campo.equals("item") || !Objects.equals(antes.get(campo), depois.get(campo))) {
                anteriores.put(campo, antes.get(campo));
                novos.put(campo, depois.get(campo));
            }
        }
        registrarEvento(TipoEventoEncomenda.ALTERACAO_APROVADA, solicitacao.getAnalisadaPor(), quando,
                anteriores, novos, solicitacao.getJustificativa(), false);
    }

    private Map<String, Object> fotografiaDaAlteracao(ItemEncomenda item) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("precoTotal", precoTotal().toPlainString());
        dados.put("prazoPrometido", prazoPrometido.toString());
        dados.put("aprovadaPor", idDe(aprovadaPor));
        dados.put("aprovadaEm", textoDe(aprovadaEm));
        dados.put("cienciaPor", idDe(cienciaPor));
        dados.put("cienciaEm", textoDe(cienciaEm));
        dados.put("materiaisConferidosPor", idDe(materiaisConferidosPor));
        dados.put("materiaisConferidosEm", textoDe(materiaisConferidosEm));
        if (item != null) {
            dados.put("item", item.getOrdem() + 1);
            dados.put("quantidade", item.getQuantidade());
            dados.put("personalizacao", item.getPersonalizacao());
        }
        return dados;
    }

    private static Long idDe(Usuario usuario) {
        return usuario == null ? null : usuario.getId();
    }

    private static String textoDe(Instant instante) {
        return instante == null ? null : instante.toString();
    }

    /** Evento de status visível ao cliente: só o status; motivos internos ficam nas colunas da encomenda. */
    private void registrarStatus(TipoEventoEncomenda evento, Usuario autor, Instant quando, StatusEncomenda anterior) {
        registrarEvento(evento, autor, quando, anterior == null ? null : Map.of("status", anterior.name()),
                Map.of("status", status.name()), null, true);
    }

    private void registrarEvento(TipoEventoEncomenda evento, Usuario autor, Instant quando, Map<String, Object> antes,
                                 Map<String, Object> depois, String justificativa, boolean visivelAoCliente) {
        historico.add(new HistoricoEncomenda(this, autor, evento, quando, antes, depois, justificativa, visivelAoCliente));
    }

    void registrarMudancaDeSolicitacao(TipoEventoEncomenda evento, Usuario autor, Instant quando,
                                        StatusSolicitacaoAlteracao anterior, SolicitacaoAlteracao solicitacao,
                                        String justificativa) {
        registrarEvento(evento, autor, quando, referenciaDa(solicitacao, anterior.name()),
                referenciaDa(solicitacao, solicitacao.getStatus().name()), justificativa, false);
    }

    private static Map<String, Object> referenciaDa(SolicitacaoAlteracao solicitacao, String status) {
        Map<String, Object> dados = new LinkedHashMap<>();
        // antes de salvar a solicitação ainda não tem id; o instante dela a identifica
        if (solicitacao.getId() == null) {
            dados.put("solicitadaEm", solicitacao.getSolicitadaEm().toString());
        } else {
            dados.put("solicitacao", solicitacao.getId());
        }
        dados.put("status", status);
        return dados;
    }

    private void exigirItemDaEncomenda(ItemEncomenda item) {
        if (!mesmaEncomenda(item.getEncomenda())) {
            throw new DadosInvalidosException("O item não pertence à encomenda.");
        }
    }

    public ImpedimentoProducao registrarImpedimento(String descricao, Usuario responsavel, Instant quando) {
        exigirEmAberto();
        ImpedimentoProducao impedimento = new ImpedimentoProducao(this, descricao, responsavel, quando);
        impedimentos.add(impedimento);
        return impedimento;
    }

    public void conferirMateriais(Usuario funcionario, Instant quando) {
        exigirStatus(StatusEncomenda.APROVADA);
        Objects.requireNonNull(quando);
        if (quando.isBefore(aprovadaEm)) {
            throw new DadosInvalidosException("Confira os materiais após a aprovação da encomenda.");
        }
        materiaisConferidosPor = Objects.requireNonNull(funcionario);
        materiaisConferidosEm = quando;
    }

    public void confirmarCiencia(int alteracoesConsultadas, Usuario funcionario, Instant quando) {
        exigirStatus(StatusEncomenda.APROVADA);
        Objects.requireNonNull(funcionario, "Informe quem confirmou a leitura.");
        Objects.requireNonNull(quando, "Informe quando a leitura foi confirmada.");
        if (alteracoesConsultadas != numeroAlteracoes || quando.isBefore(aprovadaEm) || cienciaEm != null) {
            throw new RegraNegocioException("A ciência exige a especificação vigente da encomenda.");
        }
        cienciaPor = funcionario;
        cienciaEm = quando;
    }

    public void iniciarProducao(Usuario autor, Instant quando) {
        exigirStatus(StatusEncomenda.APROVADA);
        Objects.requireNonNull(autor, "Informe quem iniciou a produção.");
        Objects.requireNonNull(quando);
        if (impedimentos.stream().anyMatch(ImpedimentoProducao::estaAberto)) {
            throw new RegraNegocioException("Resolva os impedimentos antes de iniciar a produção.");
        }
        if (solicitacoes.stream().anyMatch(solicitacao -> solicitacao.bloqueiaProducaoEm(quando))) {
            throw new RegraNegocioException("Resolva as solicitações de alteração válidas em aberto.");
        }
        if (materiaisConferidosEm == null || quando.isBefore(materiaisConferidosEm)) {
            throw new RegraNegocioException("Confira os materiais antes de iniciar a produção.");
        }
        if (cienciaEm == null || quando.isBefore(cienciaEm)) {
            throw new RegraNegocioException("Confirme a leitura da especificação vigente antes de iniciar a produção.");
        }
        for (SolicitacaoAlteracao solicitacao : solicitacoes) {
            if (solicitacao.estaEmAberto()) {
                solicitacao.expirar(quando);
            }
        }
        status = StatusEncomenda.EM_PRODUCAO;
        registrarStatus(TipoEventoEncomenda.STATUS_ALTERADO, autor, quando, StatusEncomenda.APROVADA);
    }

    public void marcarPronta(Usuario autor, Instant quando) {
        exigirStatus(StatusEncomenda.EM_PRODUCAO);
        Objects.requireNonNull(autor, "Informe quem marcou a encomenda como pronta.");
        Objects.requireNonNull(quando, "Informe quando a encomenda ficou pronta.");
        status = StatusEncomenda.PRONTA;
        registrarStatus(TipoEventoEncomenda.STATUS_ALTERADO, autor, quando, StatusEncomenda.EM_PRODUCAO);
    }

    public void registrarEntrega(Usuario autor, Instant quando, ModalidadeEntrega modalidade,
                                     BigDecimal saldoEmAberto) {
        exigirStatus(StatusEncomenda.PRONTA);
        if (decimalNaoNegativo(saldoEmAberto, 2, "O saldo em aberto").signum() > 0) {
            throw new RegraNegocioException("Quite o saldo antes de registrar a entrega.");
        }
        Objects.requireNonNull(autor, "Informe quem registrou a entrega.");
        Objects.requireNonNull(modalidade, "Informe a modalidade da entrega.");
        Objects.requireNonNull(quando, "Informe o momento da entrega.");
        entregaRegistradaPor = autor;
        entregueEm = quando;
        modalidadeEntrega = modalidade;
        status = StatusEncomenda.ENTREGUE;
        registrarStatus(TipoEventoEncomenda.ENTREGUE, autor, quando, StatusEncomenda.PRONTA);
    }

    public void cancelar(Usuario autor, String justificativa, Instant quando) {
        exigirEmAberto();
        Objects.requireNonNull(autor, "Informe quem cancelou a encomenda.");
        Objects.requireNonNull(quando, "Informe quando a encomenda foi cancelada.");
        if (quando.isBefore(cadastradaEm) || (aprovadaEm != null && quando.isBefore(aprovadaEm))
                || solicitacoes.stream().anyMatch(solicitacao -> quando.isBefore(solicitacao.getSolicitadaEm()))) {
            throw new DadosInvalidosException("A data do cancelamento antecede uma operação da encomenda.");
        }
        StatusEncomenda anterior = status;
        motivoCancelamento = texto(justificativa, "a justificativa do cancelamento");
        status = StatusEncomenda.CANCELADA;
        solicitacoes.forEach(SolicitacaoAlteracao::cancelar);
        registrarStatus(TipoEventoEncomenda.CANCELADA, autor, quando, anterior);
    }

    public boolean mesmaEncomenda(Encomenda outra) {
        return outra != null && (this == outra || (id != null && id.equals(outra.getId())));
    }

    public BigDecimal precoTotal() {
        return precoBruto == null ? null : precoBruto.subtract(desconto);
    }

    public int getNumeroAlteracoes() {
        return numeroAlteracoes;
    }

    public List<HistoricoEncomenda> getHistorico() {
        return List.copyOf(historico);
    }

    public Long getId() {
        return id;
    }

    private void definirPlanejamento(BigDecimal precoBruto, BigDecimal desconto, LocalDate prazoPrometido,
                                     LocalDate inicioPlanejadoEm, LocalDate limiteAlteracao, Instant quando) {
        BigDecimal precoValidado = decimalComPrecisao(precoBruto, 15, 2, "O preço bruto");
        BigDecimal descontoValidado = decimalComPrecisao(desconto, 15, 2, "O desconto");
        Objects.requireNonNull(prazoPrometido, "Informe o prazo prometido.");
        Objects.requireNonNull(inicioPlanejadoEm, "Informe o início planejado.");
        Objects.requireNonNull(limiteAlteracao, "Informe o limite de alteração.");
        if (descontoValidado.compareTo(precoValidado) > 0) {
            throw new DadosInvalidosException("O desconto não pode superar o preço bruto.");
        }
        LocalDate hoje = dataDaOperacao(quando);
        exigirDataAtualOuFutura(prazoPrometido, hoje, "O prazo prometido");
        exigirDataAtualOuFutura(inicioPlanejadoEm, hoje, "A data do início planejado");
        exigirDataAtualOuFutura(limiteAlteracao, hoje, "O limite de alteração");
        if (inicioPlanejadoEm.isAfter(prazoPrometido)) {
            throw new DadosInvalidosException("O início planejado não pode passar do prazo prometido.");
        }
        if (limiteAlteracao.isAfter(inicioPlanejadoEm)) {
            throw new DadosInvalidosException("O limite de alteração não pode passar da data do início planejado.");
        }
        this.precoBruto = precoValidado;
        this.desconto = descontoValidado;
        this.prazoPrometido = prazoPrometido;
        this.inicioPlanejadoEm = inicioPlanejadoEm;
        this.limiteAlteracao = limiteAlteracao;
    }

    boolean passouDoLimiteDeAlteracao(Instant quando) {
        return dataDaOperacao(quando).isAfter(limiteAlteracao);
    }

    private static LocalDate dataDaOperacao(Instant quando) {
        return LocalDate.ofInstant(quando, FUSO_DA_OPERACAO);
    }

    private static void exigirDataAtualOuFutura(LocalDate data, LocalDate hoje, String campo) {
        if (data.isBefore(hoje)) {
            throw new DadosInvalidosException(campo + " deve ser hoje ou uma data futura.");
        }
    }

    private void exigirStatus(StatusEncomenda esperado) {
        if (status != esperado) {
            throw new RegraNegocioException("A operação exige uma encomenda em estado " + esperado + ".");
        }
    }

    private void exigirEmAberto() {
        if (status == StatusEncomenda.REPROVADA || status == StatusEncomenda.CANCELADA
                || status == StatusEncomenda.ENTREGUE) {
            throw new RegraNegocioException("A encomenda já foi encerrada.");
        }
    }

    public String getCodigo() {
        return codigo;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public Usuario getCadastradaPor() {
        return cadastradaPor;
    }

    public CanalOrigem getCanalOrigem() {
        return canalOrigem;
    }

    public LocalDate getDataSolicitada() {
        return dataSolicitada;
    }

    public Instant getCadastradaEm() {
        return cadastradaEm;
    }

    public StatusEncomenda getStatus() {
        return status;
    }

    public String getMotivoReprovacao() {
        return motivoReprovacao;
    }

    public String getMotivoCancelamento() {
        return motivoCancelamento;
    }

    public BigDecimal getPrecoBruto() {
        return precoBruto;
    }

    public BigDecimal getDesconto() {
        return desconto;
    }

    public LocalDate getPrazoPrometido() {
        return prazoPrometido;
    }

    public LocalDate getInicioPlanejadoEm() {
        return inicioPlanejadoEm;
    }

    public LocalDate getLimiteAlteracao() {
        return limiteAlteracao;
    }

    public Usuario getAprovadaPor() {
        return aprovadaPor;
    }

    public Instant getAprovadaEm() {
        return aprovadaEm;
    }

    public Usuario getCienciaPor() {
        return cienciaPor;
    }

    public Instant getCienciaEm() {
        return cienciaEm;
    }

    public List<ItemEncomenda> getItens() {
        return List.copyOf(itens);
    }

    public List<SolicitacaoAlteracao> getSolicitacoes() {
        return List.copyOf(solicitacoes);
    }

    public List<ImpedimentoProducao> getImpedimentos() {
        return List.copyOf(impedimentos);
    }

    public Usuario getMateriaisConferidosPor() {
        return materiaisConferidosPor;
    }

    public Instant getMateriaisConferidosEm() {
        return materiaisConferidosEm;
    }

    public Usuario getEntregaRegistradaPor() {
        return entregaRegistradaPor;
    }

    public Instant getEntregueEm() {
        return entregueEm;
    }

    public ModalidadeEntrega getModalidadeEntrega() {
        return modalidadeEntrega;
    }
}

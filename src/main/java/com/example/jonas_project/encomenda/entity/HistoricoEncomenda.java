package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.enums.StatusSolicitacaoAlteracao;
import com.example.jonas_project.encomenda.enums.TipoEventoEncomenda;
import com.example.jonas_project.usuario.entity.Usuario;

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
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@Entity
@Table(name = "historicos_encomenda")
public class HistoricoEncomenda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "encomenda_id", nullable = false)
    private Encomenda encomenda;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoEventoEncomenda operacao;

    @Column(name = "ocorrida_em", nullable = false)
    private Instant ocorridaEm;

    /** Só os campos alterados, por nome; o id da encomenda já está em encomenda_id. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dados_anteriores", columnDefinition = "jsonb")
    private Map<String, Object> dadosAnteriores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dados_novos", columnDefinition = "jsonb")
    private Map<String, Object> dadosNovos;

    @Column(columnDefinition = "text")
    private String justificativa;

    @Column(name = "visivel_ao_cliente", nullable = false)
    private boolean visivelAoCliente;

    protected HistoricoEncomenda() {
    }

    public HistoricoEncomenda(Encomenda encomenda, Usuario autor, TipoEventoEncomenda operacao,
                              Instant ocorridaEm, Map<String, Object> dadosAnteriores, Map<String, Object> dadosNovos,
                              String justificativa, boolean visivelAoCliente) {
        this.encomenda = Objects.requireNonNull(encomenda);
        this.autor = autor;
        this.operacao = Objects.requireNonNull(operacao);
        this.ocorridaEm = Objects.requireNonNull(ocorridaEm);
        this.dadosAnteriores = copiar(dadosAnteriores);
        this.dadosNovos = copiar(dadosNovos);
        this.justificativa = justificativa;
        this.visivelAoCliente = visivelAoCliente;
    }

    /** Mudança de status: antes e depois guardam só o status; o resto já está na própria encomenda. */
    static HistoricoEncomenda mudancaDeStatus(Encomenda encomenda, TipoEventoEncomenda evento, Usuario autor,
                                               Instant quando, StatusEncomenda anterior) {
        return new HistoricoEncomenda(encomenda, autor, evento, quando,
                anterior == null ? null : Map.of("status", anterior.name()),
                Map.of("status", encomenda.getStatus().name()), null, true);
    }

    static HistoricoEncomenda mudancaDeSolicitacao(SolicitacaoAlteracao solicitacao, TipoEventoEncomenda evento,
                                                    Usuario autor, Instant quando,
                                                    StatusSolicitacaoAlteracao anterior, String justificativa) {
        return new HistoricoEncomenda(solicitacao.getEncomenda(), autor, evento, quando,
                referenciaDa(solicitacao, anterior), referenciaDa(solicitacao, solicitacao.getStatus()),
                justificativa, false);
    }

    /** Grava só os campos que mudaram entre as duas fotografias; "item" fica para dizer qual item mudou. */
    static HistoricoEncomenda alteracaoAplicada(Encomenda encomenda, Usuario autor, Instant quando,
                                                 Map<String, Object> antes, Map<String, Object> depois,
                                                 String justificativa) {
        Map<String, Object> anteriores = new LinkedHashMap<>();
        Map<String, Object> novos = new LinkedHashMap<>();
        for (String campo : depois.keySet()) {
            if (campo.equals("item") || !Objects.equals(antes.get(campo), depois.get(campo))) {
                anteriores.put(campo, antes.get(campo));
                novos.put(campo, depois.get(campo));
            }
        }
        return new HistoricoEncomenda(encomenda, autor, TipoEventoEncomenda.ALTERACAO_APROVADA, quando,
                anteriores, novos, justificativa, false);
    }

    /** Campos da especificação que uma alteração pode mudar, no formato gravado no JSON. */
    static Map<String, Object> fotografiaDaEspecificacao(Encomenda encomenda, ItemEncomenda item) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("precoTotal", encomenda.precoTotal().toPlainString());
        dados.put("prazoPrometido", encomenda.getPrazoPrometido().toString());
        dados.put("aprovadaPor", idDe(encomenda.getAprovadaPor()));
        dados.put("aprovadaEm", textoDe(encomenda.getAprovadaEm()));
        dados.put("cienciaPor", idDe(encomenda.getCienciaPor()));
        dados.put("cienciaEm", textoDe(encomenda.getCienciaEm()));
        dados.put("materiaisConferidosPor", idDe(encomenda.getMateriaisConferidosPor()));
        dados.put("materiaisConferidosEm", textoDe(encomenda.getMateriaisConferidosEm()));
        if (item != null) {
            dados.put("item", item.getOrdem() + 1);
            dados.put("quantidade", item.getQuantidade());
            dados.put("personalizacao", item.getPersonalizacao());
        }
        return dados;
    }

    private static Map<String, Object> referenciaDa(SolicitacaoAlteracao solicitacao, StatusSolicitacaoAlteracao status) {
        Map<String, Object> dados = new LinkedHashMap<>();
        // antes de salvar a solicitação ainda não tem id; o instante dela a identifica
        if (solicitacao.getId() == null) {
            dados.put("solicitadaEm", solicitacao.getSolicitadaEm().toString());
        } else {
            dados.put("solicitacao", solicitacao.getId());
        }
        dados.put("status", status.name());
        return dados;
    }

    private static Long idDe(Usuario usuario) {
        return usuario == null ? null : usuario.getId();
    }

    private static String textoDe(Instant instante) {
        return instante == null ? null : instante.toString();
    }

    public Long getId() {
        return id;
    }

    public Encomenda getEncomenda() {
        return encomenda;
    }

    public Usuario getAutor() {
        return autor;
    }

    public TipoEventoEncomenda getOperacao() {
        return operacao;
    }

    public Instant getOcorridaEm() {
        return ocorridaEm;
    }

    public Map<String, Object> getDadosAnteriores() {
        return dadosAnteriores == null ? null : Collections.unmodifiableMap(dadosAnteriores);
    }

    public Map<String, Object> getDadosNovos() {
        return dadosNovos == null ? null : Collections.unmodifiableMap(dadosNovos);
    }

    // LinkedHashMap aceita valor nulo (ex.: ciência zerada), o que Map.copyOf não aceita
    private static Map<String, Object> copiar(Map<String, Object> dados) {
        return dados == null ? null : new LinkedHashMap<>(dados);
    }

    public String getJustificativa() {
        return justificativa;
    }

    public boolean isVisivelAoCliente() {
        return visivelAoCliente;
    }
}

package com.example.jonas_project.encomenda.entity;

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

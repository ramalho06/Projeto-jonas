package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

import static com.example.jonas_project.common.exception.ValidacaoDominio.decimalComPrecisao;
import static com.example.jonas_project.encomenda.entity.CalendarioOperacao.exigirHojeOuFuturo;

/** Preço e datas definidos na aprovação; fica nulo na encomenda enquanto ela está pendente. */
@Embeddable
public class Planejamento {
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

    protected Planejamento() {
    }

    /** Exige desconto até o preço bruto, datas a partir de hoje e limite de alteração ≤ início ≤ prazo. */
    Planejamento(BigDecimal precoBruto, BigDecimal desconto, LocalDate prazoPrometido,
                 LocalDate inicioPlanejadoEm, LocalDate limiteAlteracao, LocalDate hoje) {
        this.precoBruto = decimalComPrecisao(precoBruto, 15, 2, "O preço bruto");
        this.desconto = decimalComPrecisao(desconto, 15, 2, "O desconto");
        this.prazoPrometido = Objects.requireNonNull(prazoPrometido, "Informe o prazo prometido.");
        this.inicioPlanejadoEm = Objects.requireNonNull(inicioPlanejadoEm, "Informe o início planejado.");
        this.limiteAlteracao = Objects.requireNonNull(limiteAlteracao, "Informe o limite de alteração.");
        if (this.desconto.compareTo(this.precoBruto) > 0) {
            throw new DadosInvalidosException("O desconto não pode superar o preço bruto.");
        }
        exigirHojeOuFuturo(prazoPrometido, hoje, "O prazo prometido");
        exigirHojeOuFuturo(inicioPlanejadoEm, hoje, "A data do início planejado");
        exigirHojeOuFuturo(limiteAlteracao, hoje, "O limite de alteração");
        if (inicioPlanejadoEm.isAfter(prazoPrometido)) {
            throw new DadosInvalidosException("O início planejado não pode passar do prazo prometido.");
        }
        if (limiteAlteracao.isAfter(inicioPlanejadoEm)) {
            throw new DadosInvalidosException("O limite de alteração não pode passar da data do início planejado.");
        }
    }

    private Planejamento(Planejamento base, BigDecimal precoBruto, LocalDate prazoPrometido) {
        this.precoBruto = precoBruto;
        this.desconto = base.desconto;
        this.prazoPrometido = prazoPrometido;
        this.inicioPlanejadoEm = base.inicioPlanejadoEm;
        this.limiteAlteracao = base.limiteAlteracao;
    }

    /** Alteração aprovada: o desconto se mantém sobre o novo preço total. */
    Planejamento comAlteracao(BigDecimal novoPrecoTotal, LocalDate novoPrazo) {
        return new Planejamento(this, novoPrecoTotal.add(desconto), novoPrazo);
    }

    BigDecimal precoTotal() {
        return precoBruto.subtract(desconto);
    }

    boolean passouDoLimite(LocalDate dia) {
        return dia.isAfter(limiteAlteracao);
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
}

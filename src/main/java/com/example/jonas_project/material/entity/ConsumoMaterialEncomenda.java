package com.example.jonas_project.material.entity;

import com.example.jonas_project.encomenda.entity.Encomenda;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "consumos_material_encomenda")
public class ConsumoMaterialEncomenda {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "encomenda_id", nullable = false)
    private Encomenda encomenda;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_id", nullable = false)
    private Material material;

    @Column(name = "quantidade_necessaria", nullable = false, precision = 22, scale = 3)
    private BigDecimal quantidadeNecessaria;

    @Column(name = "quantidade_baixada", nullable = false, precision = 22, scale = 3)
    private BigDecimal quantidadeBaixada;

    @Column(name = "encerrado_em")
    private Instant encerradoEm;

    protected ConsumoMaterialEncomenda() {
    }

    public ConsumoMaterialEncomenda(Encomenda encomenda, Material material,
                                    BigDecimal quantidadeNecessaria, BigDecimal quantidadeBaixada) {
        this.encomenda = encomenda;
        this.material = material;
        this.quantidadeNecessaria = quantidadeNecessaria;
        this.quantidadeBaixada = quantidadeBaixada;
    }

    public Material getMaterial() {
        return material;
    }

    public BigDecimal getQuantidadeBaixada() {
        return quantidadeBaixada;
    }

    public void encerrar(Instant quando) {
        encerradoEm = quando;
    }
}

package com.example.jonas_project.material.dto;

import java.math.BigDecimal;

public record PendenciaMaterialResponse(
        Long id,
        String encomendaCodigo,
        Long materialId,
        String materialNome,
        String unidadeMedida,
        BigDecimal quantidadePendente,
        BigDecimal quantidadeDisponivel
) {
}

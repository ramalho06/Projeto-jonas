package com.example.jonas_project.material.dto;

import com.example.jonas_project.material.enums.TipoMovimentacaoEstoque;

import java.math.BigDecimal;
import java.time.Instant;

public record MovimentacaoEstoqueResponse(
        Long id,
        TipoMovimentacaoEstoque tipo,
        BigDecimal quantidade,
        Long autorId,
        Instant ocorridaEm,
        String motivo
) {
}

package com.example.jonas_project.material.dto;

import com.example.jonas_project.material.enums.TipoMovimentacaoEstoque;

import java.math.BigDecimal;

public record RegistrarMovimentacaoRequest(
        TipoMovimentacaoEstoque tipo,
        BigDecimal quantidade,
        String motivo
) {
}

package com.example.jonas_project.material.dto;

import java.math.BigDecimal;

public record MaterialResponse(
        Long id,
        String nome,
        String unidadeMedida,
        BigDecimal quantidadeFisica,
        BigDecimal quantidadeReservada,
        BigDecimal quantidadeDisponivel
) {
}

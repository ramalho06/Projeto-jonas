package com.example.jonas_project.encomenda.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AprovarEncomendaRequest(BigDecimal precoBruto, BigDecimal desconto, LocalDate prazoPrometido,
                                     LocalDate inicioPlanejadoEm, LocalDate limiteAlteracao) {
}

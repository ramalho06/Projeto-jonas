package com.example.jonas_project.encomenda.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record AprovarEncomendaRequest(BigDecimal precoBruto, BigDecimal desconto, BigDecimal esforcoHoras,
                                     LocalDate prazoPrometido, Instant inicioPlanejadoEm, Instant limiteAlteracao) {
}

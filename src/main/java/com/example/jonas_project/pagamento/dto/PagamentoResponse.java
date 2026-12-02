package com.example.jonas_project.pagamento.dto;

import com.example.jonas_project.pagamento.enums.FormaPagamento;

import java.math.BigDecimal;
import java.time.Instant;

public record PagamentoResponse(Long id, BigDecimal valor, FormaPagamento forma, Instant recebidoEm, Instant estornadoEm) {
}

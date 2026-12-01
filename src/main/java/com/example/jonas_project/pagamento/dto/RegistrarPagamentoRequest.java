package com.example.jonas_project.pagamento.dto;

import com.example.jonas_project.pagamento.enums.FormaPagamento;

import java.math.BigDecimal;

public record RegistrarPagamentoRequest(String chaveOperacao, BigDecimal valor, FormaPagamento forma) {
}

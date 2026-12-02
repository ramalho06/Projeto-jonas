package com.example.jonas_project.pagamento.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumoPagamentosResponse(BigDecimal totalPago, BigDecimal saldoEmAberto,
                                       List<PagamentoResponse> pagamentos) {
}

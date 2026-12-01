package com.example.jonas_project.pagamento.mapper;

import com.example.jonas_project.pagamento.dto.PagamentoResponse;
import com.example.jonas_project.pagamento.entity.Pagamento;

public final class PagamentoMapper {
    private PagamentoMapper() {
    }

    public static PagamentoResponse paraResponse(Pagamento pagamento) {
        return new PagamentoResponse(pagamento.getId(), pagamento.getValor(), pagamento.getForma(),
                pagamento.getRecebidoEm(), pagamento.getEstornadoEm());
    }
}

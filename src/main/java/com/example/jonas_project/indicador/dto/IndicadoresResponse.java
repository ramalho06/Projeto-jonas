package com.example.jonas_project.indicador.dto;

import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** valores é nulo para quem não é ADMINISTRADOR. */
public record IndicadoresResponse(LocalDate inicio, LocalDate fim, long cadastradas,
                                  Map<StatusEncomenda, Long> mudancasDeStatus,
                                  Map<StatusEncomenda, Long> situacaoAtual,
                                  List<Canal> canais, Valores valores) {
    public record Canal(CanalOrigem canal, long quantidade) {
    }

    public record Valores(BigDecimal vendido, BigDecimal recebido, BigDecimal valorMedioPorPedido) {
    }
}

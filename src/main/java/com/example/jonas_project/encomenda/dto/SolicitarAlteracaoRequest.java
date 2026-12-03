package com.example.jonas_project.encomenda.dto;

import com.example.jonas_project.encomenda.enums.CanalOrigem;

import java.math.BigDecimal;
import java.time.LocalDate;

/** precoProposto é o novo preço total (com o desconto já aplicado); itemId acompanha quantidade ou personalização. */
public record SolicitarAlteracaoRequest(CanalOrigem canal, BigDecimal precoProposto, LocalDate prazoProposto,
                                        Long itemId, Integer quantidadeProposta, String personalizacaoProposta) {
}

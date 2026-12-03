package com.example.jonas_project.encomenda.dto;

import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.StatusSolicitacaoAlteracao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SolicitacaoAlteracaoResponse(Long id, StatusSolicitacaoAlteracao status, CanalOrigem canal,
                                           Instant solicitadaEm, String registradaPor, BigDecimal precoProposto,
                                           LocalDate prazoProposto, Long itemId, String item,
                                           Integer quantidadeProposta, String personalizacaoProposta,
                                           String analisadaPor, Instant analisadaEm, String justificativa,
                                           Instant concordanciaEm) {
}

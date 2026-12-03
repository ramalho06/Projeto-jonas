package com.example.jonas_project.encomenda.dto;

import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.ModalidadeEntrega;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record EncomendaResponse(String codigo, Long clienteId, String cliente, CanalOrigem canalOrigem,
                                StatusEncomenda status, LocalDate dataSolicitada, Instant cadastradaEm,
                                BigDecimal precoBruto, BigDecimal desconto, BigDecimal precoTotal,
                                LocalDate prazoPrometido, LocalDate inicioPlanejadoEm,
                                LocalDate limiteAlteracao, int numeroAlteracoes, Instant cienciaEm,
                                Instant materiaisConferidosEm, Instant entregueEm, ModalidadeEntrega modalidadeEntrega,
                                String motivoCancelamento,
                                List<Item> itens) {
    public record Item(Long id, String tipoProduto, int quantidade, String personalizacao,
                       MaterialDoItem material) {
    }

    public record MaterialDoItem(Long id, String nome) {
    }
}

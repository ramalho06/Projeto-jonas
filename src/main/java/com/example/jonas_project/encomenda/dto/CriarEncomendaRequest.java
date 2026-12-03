package com.example.jonas_project.encomenda.dto;

import com.example.jonas_project.encomenda.enums.CanalOrigem;

import java.time.LocalDate;
import java.util.List;

public record CriarEncomendaRequest(Long clienteId, CanalOrigem canalOrigem,
                                   LocalDate dataSolicitada, List<Item> itens) {
    public record Item(String tipoProduto, int quantidade, String personalizacao, Long materialId) {
    }
}

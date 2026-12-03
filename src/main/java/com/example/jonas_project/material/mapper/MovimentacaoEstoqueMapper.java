package com.example.jonas_project.material.mapper;

import com.example.jonas_project.material.dto.MovimentacaoEstoqueResponse;
import com.example.jonas_project.material.entity.MovimentacaoEstoque;

public final class MovimentacaoEstoqueMapper {
    private MovimentacaoEstoqueMapper() {
    }

    public static MovimentacaoEstoqueResponse paraResponse(MovimentacaoEstoque movimento) {
        return new MovimentacaoEstoqueResponse(
                movimento.getId(),
                movimento.getTipo(),
                movimento.getQuantidade(),
                movimento.getAutor().getId(),
                movimento.getOcorridaEm(),
                movimento.getMotivo()
        );
    }
}

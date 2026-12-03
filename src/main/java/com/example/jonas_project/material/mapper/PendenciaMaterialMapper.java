package com.example.jonas_project.material.mapper;

import com.example.jonas_project.material.dto.PendenciaMaterialResponse;
import com.example.jonas_project.material.entity.ConsumoMaterialEncomenda;
import com.example.jonas_project.material.entity.Material;

public final class PendenciaMaterialMapper {
    private PendenciaMaterialMapper() {
    }

    public static PendenciaMaterialResponse paraResponse(ConsumoMaterialEncomenda consumo) {
        Material material = consumo.getMaterial();
        return new PendenciaMaterialResponse(
                consumo.getId(),
                consumo.getEncomenda().getCodigo(),
                material.getId(),
                material.getNome(),
                material.getUnidadeMedida(),
                consumo.quantidadePendente(),
                material.saldoDisponivel()
        );
    }
}

package com.example.jonas_project.material.mapper;

import com.example.jonas_project.material.dto.MaterialResponse;
import com.example.jonas_project.material.entity.Material;

public final class MaterialMapper {
    private MaterialMapper() {
    }

    public static MaterialResponse paraResponse(Material material) {
        return new MaterialResponse(
                material.getId(),
                material.getNome(),
                material.getUnidadeMedida(),
                material.getQuantidadeFisica(),
                material.getQuantidadeReservada(),
                material.saldoDisponivel()
        );
    }
}

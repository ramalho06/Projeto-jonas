package com.example.jonas_project.material.repository;

import com.example.jonas_project.material.entity.MovimentacaoEstoque;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {
    List<MovimentacaoEstoque> findByMaterialIdOrderByOcorridaEmDescIdDesc(Long materialId);
}

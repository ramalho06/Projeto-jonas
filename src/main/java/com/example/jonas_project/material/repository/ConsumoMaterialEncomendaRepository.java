package com.example.jonas_project.material.repository;

import com.example.jonas_project.material.entity.ConsumoMaterialEncomenda;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConsumoMaterialEncomendaRepository extends JpaRepository<ConsumoMaterialEncomenda, Long> {
    List<ConsumoMaterialEncomenda> findByEncomendaIdAndEncerradoEmIsNullOrderByMaterialId(Long encomendaId);
}

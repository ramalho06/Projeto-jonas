package com.example.jonas_project.material.repository;

import com.example.jonas_project.material.entity.ConsumoMaterialEncomenda;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConsumoMaterialEncomendaRepository extends JpaRepository<ConsumoMaterialEncomenda, Long> {
    List<ConsumoMaterialEncomenda> findByEncomendaIdAndEncerradoEmIsNullOrderByMaterialId(Long encomendaId);

    @EntityGraph(attributePaths = {"encomenda", "material"})
    @Query("""
            select c from ConsumoMaterialEncomenda c
            where c.encerradoEm is null and c.quantidadeBaixada < c.quantidadeNecessaria
            order by c.id
            """)
    List<ConsumoMaterialEncomenda> listarPendencias();

    @Query("select c.encomenda.codigo from ConsumoMaterialEncomenda c where c.id = :id")
    Optional<String> buscarCodigoEncomenda(@Param("id") Long id);
}

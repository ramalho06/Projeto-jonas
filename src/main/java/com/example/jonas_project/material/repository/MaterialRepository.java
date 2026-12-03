package com.example.jonas_project.material.repository;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.material.entity.Material;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface MaterialRepository extends JpaRepository<Material, Long> {
    List<Material> findAllByArquivadoFalseOrderByNomeAscIdAsc();

    @Query(value = "select * from materiais where id = :id for update", nativeQuery = true)
    Optional<Material> travarPorId(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select m from Material m where m.id in :ids order by m.id")
    List<Material> travarParaVinculo(@Param("ids") List<Long> ids);

    @Query("""
            select count(item) from ItemEncomenda item
            join item.materiais requisito
            where requisito.material.id = :id
              and item.encomenda.status in :status
            """)
    long contarVinculosPorStatus(@Param("id") Long id,
                                @Param("status") Set<StatusEncomenda> status);

    @Query(value = """
            select exists (
                select 1 from consumos_material_encomenda c
                where c.material_id = :id
                  and c.encerrado_em is null
                  and c.quantidade_baixada < c.quantidade_necessaria
            )
            """, nativeQuery = true)
    boolean temPendenciaAberta(@Param("id") Long id);

    @Query(value = """
            select exists (select 1 from materiais_item_encomenda where material_id = :id)
                or exists (select 1 from movimentacoes_estoque where material_id = :id)
                or exists (select 1 from reservas_material where material_id = :id)
                or exists (select 1 from consumos_material_encomenda where material_id = :id)
            """, nativeQuery = true)
    boolean temHistorico(@Param("id") Long id);

    default Material buscarParaAtualizar(Long id) {
        return travarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }
}

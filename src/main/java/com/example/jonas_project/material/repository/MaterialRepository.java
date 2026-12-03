package com.example.jonas_project.material.repository;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.material.entity.Material;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MaterialRepository extends JpaRepository<Material, Long> {
    List<Material> findAllByOrderByNomeAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Material m where m.id = :id")
    Optional<Material> travarPorId(@Param("id") Long id);

    default Material buscarParaAtualizar(Long id) {
        return travarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }
}

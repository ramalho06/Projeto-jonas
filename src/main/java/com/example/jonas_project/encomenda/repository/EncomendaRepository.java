package com.example.jonas_project.encomenda.repository;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.encomenda.entity.Encomenda;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EncomendaRepository extends JpaRepository<Encomenda, Long> {
    Optional<Encomenda> findByCodigo(String codigo);

    @EntityGraph(attributePaths = "cliente")
    List<Encomenda> findAllByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Encomenda e where e.codigo = :codigo")
    Optional<Encomenda> travarPorCodigo(String codigo);

    default Encomenda buscarParaAtualizar(String codigo) {
        return travarPorCodigo(codigo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada."));
    }
}

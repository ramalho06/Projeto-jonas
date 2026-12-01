package com.example.jonas_project.pagamento.repository;

import com.example.jonas_project.pagamento.entity.Pagamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PagamentoRepository extends JpaRepository<Pagamento, Long> {
    List<Pagamento> findByEncomendaIdOrderById(Long encomendaId);

    Optional<Pagamento> findByEncomendaIdAndChaveOperacao(Long encomendaId, String chaveOperacao);
}

package com.example.jonas_project.material.service;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.material.entity.ConsumoMaterialEncomenda;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.entity.MaterialNecessario;
import com.example.jonas_project.material.entity.ReservaMaterial;
import com.example.jonas_project.material.exception.EstoqueInsuficienteException;
import com.example.jonas_project.material.repository.ConsumoMaterialEncomendaRepository;
import com.example.jonas_project.material.repository.MaterialRepository;
import com.example.jonas_project.material.repository.MovimentacaoEstoqueRepository;
import com.example.jonas_project.material.repository.ReservaMaterialRepository;
import com.example.jonas_project.usuario.entity.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class EstoqueEncomendaService {
    private final MaterialRepository materiais;
    private final ReservaMaterialRepository reservas;
    private final MovimentacaoEstoqueRepository movimentos;
    private final ConsumoMaterialEncomendaRepository consumos;

    public EstoqueEncomendaService(MaterialRepository materiais, ReservaMaterialRepository reservas,
                                  MovimentacaoEstoqueRepository movimentos,
                                  ConsumoMaterialEncomendaRepository consumos) {
        this.materiais = materiais;
        this.reservas = reservas;
        this.movimentos = movimentos;
        this.consumos = consumos;
    }

    public void baixarParaProducao(Encomenda encomenda, Usuario autor, Instant quando,
                                   boolean confirmarFalta) {
        Map<Long, BigDecimal> necessidades = new TreeMap<>();
        for (ItemEncomenda item : encomenda.getItens()) {
            for (MaterialNecessario requisito : item.getMateriais()) {
                BigDecimal quantidade = requisito.quantidade().multiply(BigDecimal.valueOf(item.getQuantidade()));
                necessidades.merge(requisito.material().getId(), quantidade, BigDecimal::add);
            }
        }

        for (var necessidade : necessidades.entrySet()) {
            Material material = buscarMaterialTravado(necessidade.getKey());
            BigDecimal necessaria = necessidade.getValue();
            BigDecimal baixada = necessaria.min(material.saldoDisponivel());

            if (!confirmarFalta && baixada.compareTo(necessaria) < 0) {
                throw new EstoqueInsuficienteException();
            }

            if (baixada.signum() > 0) {
                ReservaMaterial reserva = reservas.save(material.reservar(encomenda, baixada, autor, quando));
                movimentos.save(material.consumir(reserva, baixada, autor, quando));
            }
            consumos.save(new ConsumoMaterialEncomenda(encomenda, material, necessaria, baixada));
        }
    }

    public void encerrarNoCancelamento(Encomenda encomenda, Usuario autor, Instant quando,
                                       boolean devolverBaixas) {
        for (ConsumoMaterialEncomenda consumo :
                consumos.findByEncomendaIdAndEncerradoEmIsNullOrderByMaterialId(encomenda.getId())) {
            if (devolverBaixas && consumo.getQuantidadeBaixada().signum() > 0) {
                Material material = buscarMaterialTravado(consumo.getMaterial().getId());
                movimentos.save(material.registrarEntrada(consumo.getQuantidadeBaixada(), autor, quando,
                        "Devolução por cancelamento da encomenda " + encomenda.getCodigo()));
            }
            consumo.encerrar(quando);
        }
    }

    private Material buscarMaterialTravado(Long id) {
        return materiais.buscarParaAtualizar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }
}

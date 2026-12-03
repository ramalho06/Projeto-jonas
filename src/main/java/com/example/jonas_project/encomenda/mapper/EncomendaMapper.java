package com.example.jonas_project.encomenda.mapper;

import com.example.jonas_project.encomenda.dto.EncomendaResponse;
import com.example.jonas_project.encomenda.dto.EncomendaResumoResponse;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.entity.MaterialNecessario;

import java.util.List;

public final class EncomendaMapper {
    private EncomendaMapper() {
    }

    public static EncomendaResumoResponse paraResumo(Encomenda encomenda) {
        return new EncomendaResumoResponse(encomenda.getCodigo(), encomenda.getCliente().getNome(),
                encomenda.getStatus(), encomenda.getDataSolicitada(), encomenda.getPrazoPrometido());
    }

    public static EncomendaResponse paraResponse(Encomenda encomenda) {
        return new EncomendaResponse(encomenda.getCodigo(), encomenda.getCliente().getId(),
                encomenda.getCliente().getNome(), encomenda.getCanalOrigem(), encomenda.getStatus(),
                encomenda.getDataSolicitada(), encomenda.getCadastradaEm(), encomenda.getPrecoBruto(),
                encomenda.getDesconto(), encomenda.precoTotal(),
                encomenda.getPrazoPrometido(), encomenda.getInicioPlanejadoEm(), encomenda.getLimiteAlteracao(),
                encomenda.getNumeroAlteracoes(), encomenda.getCienciaEm(), encomenda.getMateriaisConferidosEm(),
                encomenda.getEntregueEm(), encomenda.getModalidadeEntrega(),
                encomenda.getMotivoCancelamento(),
                encomenda.getItens().stream().map(EncomendaMapper::paraItem).toList());
    }

    private static EncomendaResponse.Item paraItem(ItemEncomenda item) {
        List<MaterialNecessario> materiais = item.getMateriais();
        EncomendaResponse.MaterialDoItem material = null;
        if (materiais.size() == 1) {
            Material estoque = materiais.getFirst().material();
            material = new EncomendaResponse.MaterialDoItem(estoque.getId(), estoque.getNome());
        }

        return new EncomendaResponse.Item(item.getId(), item.getTipoProduto(), item.getQuantidade(),
                item.getPersonalizacao(), material);
    }
}

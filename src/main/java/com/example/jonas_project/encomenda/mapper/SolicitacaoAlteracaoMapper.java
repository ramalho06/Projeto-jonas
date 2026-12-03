package com.example.jonas_project.encomenda.mapper;

import com.example.jonas_project.encomenda.dto.SolicitacaoAlteracaoResponse;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.entity.SolicitacaoAlteracao;
import com.example.jonas_project.usuario.entity.Usuario;

public final class SolicitacaoAlteracaoMapper {
    private SolicitacaoAlteracaoMapper() {
    }

    public static SolicitacaoAlteracaoResponse paraResponse(SolicitacaoAlteracao solicitacao) {
        ItemEncomenda item = solicitacao.getItem();
        return new SolicitacaoAlteracaoResponse(solicitacao.getId(), solicitacao.getStatus(), solicitacao.getCanal(),
                solicitacao.getSolicitadaEm(), nomeDe(solicitacao.getRegistradaPor()), solicitacao.getPrecoProposto(),
                solicitacao.getPrazoProposto(), item == null ? null : item.getId(),
                item == null ? null : item.getTipoProduto(), solicitacao.getQuantidadeProposta(),
                solicitacao.getPersonalizacaoProposta(), nomeDe(solicitacao.getAnalisadaPor()),
                solicitacao.getAnalisadaEm(), solicitacao.getJustificativa(), solicitacao.getConcordanciaEm());
    }

    private static String nomeDe(Usuario usuario) {
        return usuario == null ? null : usuario.getNome();
    }
}

package com.example.jonas_project.material.service;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.material.dto.PendenciaMaterialResponse;
import com.example.jonas_project.material.entity.ConsumoMaterialEncomenda;
import com.example.jonas_project.material.mapper.PendenciaMaterialMapper;
import com.example.jonas_project.material.repository.ConsumoMaterialEncomendaRepository;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class PendenciaMaterialService {
    private final ConsumoMaterialEncomendaRepository consumos;
    private final EncomendaRepository encomendas;
    private final UsuarioRepository usuarios;
    private final EstoqueEncomendaService estoque;

    public PendenciaMaterialService(ConsumoMaterialEncomendaRepository consumos,
                                    EncomendaRepository encomendas, UsuarioRepository usuarios,
                                    EstoqueEncomendaService estoque) {
        this.consumos = consumos;
        this.encomendas = encomendas;
        this.usuarios = usuarios;
        this.estoque = estoque;
    }

    @Transactional(readOnly = true)
    public List<PendenciaMaterialResponse> listar() {
        return consumos.listarPendencias().stream()
                .map(PendenciaMaterialMapper::paraResponse)
                .toList();
    }

    @Transactional
    public PendenciaMaterialResponse baixar(Long id, Long autorId) {
        Usuario autor = usuarios.buscarAtivo(autorId);
        String codigo = consumos.buscarCodigoEncomenda(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pendência não encontrada."));

        // O cancelamento usa o mesmo bloqueio antes de atualizar o consumo.
        encomendas.buscarParaAtualizar(codigo);
        ConsumoMaterialEncomenda consumo = consumos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pendência não encontrada."));

        estoque.baixarPendencia(consumo, autor, Instant.now());
        return PendenciaMaterialMapper.paraResponse(consumo);
    }
}

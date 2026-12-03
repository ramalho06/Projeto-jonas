package com.example.jonas_project.material.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.material.dto.MovimentacaoEstoqueResponse;
import com.example.jonas_project.material.dto.RegistrarMovimentacaoRequest;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.entity.MovimentacaoEstoque;
import com.example.jonas_project.material.enums.TipoMovimentacaoEstoque;
import com.example.jonas_project.material.mapper.MovimentacaoEstoqueMapper;
import com.example.jonas_project.material.repository.MaterialRepository;
import com.example.jonas_project.material.repository.MovimentacaoEstoqueRepository;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static com.example.jonas_project.common.exception.ValidacaoDominio.decimalComPrecisao;
import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;
import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Service
public class MovimentacaoEstoqueService {
    private final MaterialRepository materiais;
    private final MovimentacaoEstoqueRepository movimentos;
    private final UsuarioRepository usuarios;

    public MovimentacaoEstoqueService(MaterialRepository materiais,
                                     MovimentacaoEstoqueRepository movimentos,
                                     UsuarioRepository usuarios) {
        this.materiais = materiais;
        this.movimentos = movimentos;
        this.usuarios = usuarios;
    }

    @Transactional
    public MovimentacaoEstoqueResponse registrar(Long materialId,
                                                 RegistrarMovimentacaoRequest requisicao,
                                                 Long autorId) {
        TipoMovimentacaoEstoque tipo = obrigatorio(requisicao.tipo(), "o tipo da movimentação");
        BigDecimal quantidade = decimalComPrecisao(
                requisicao.quantidade(), 15, 3, "A quantidade da movimentação");
        String motivo = texto(requisicao.motivo(), "o motivo da movimentação");

        Usuario autor = usuarios.buscarAtivo(autorId);
        Material material = materiais.buscarParaAtualizar(materialId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
        Instant agora = Instant.now();

        MovimentacaoEstoque movimento = switch (tipo) {
            case ENTRADA -> material.registrarEntrada(quantidade, autor, agora, motivo);
            case SAIDA -> material.registrarSaida(quantidade, autor, agora, motivo);
            case PERDA -> material.registrarPerda(quantidade, autor, agora, motivo);
            case CONSUMO -> throw new DadosInvalidosException(
                    "O consumo deve ser registrado pela encomenda.");
        };

        return MovimentacaoEstoqueMapper.paraResponse(movimentos.save(movimento));
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoEstoqueResponse> listar(Long materialId) {
        if (!materiais.existsById(materialId)) {
            throw new RecursoNaoEncontradoException("Material não encontrado.");
        }

        return movimentos.findByMaterialIdOrderByOcorridaEmDescIdDesc(materialId).stream()
                .map(MovimentacaoEstoqueMapper::paraResponse)
                .toList();
    }
}

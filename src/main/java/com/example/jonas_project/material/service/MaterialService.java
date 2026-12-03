package com.example.jonas_project.material.service;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.repository.MaterialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MaterialService {
    private static final Set<StatusEncomenda> STATUS_QUE_BLOQUEIAM_REMOCAO = Set.of(
            StatusEncomenda.PENDENTE,
            StatusEncomenda.APROVADA,
            StatusEncomenda.EM_PRODUCAO,
            StatusEncomenda.PRONTA
    );

    private final MaterialRepository materiais;

    public MaterialService(MaterialRepository materiais) {
        this.materiais = materiais;
    }

    @Transactional
    public Material cadastrar(String nome) {
        return materiais.save(new Material(nome, "un"));
    }

    @Transactional(readOnly = true)
    public List<Material> listar() {
        return materiais.findAllByArquivadoFalseOrderByNomeAscIdAsc();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, Material> buscarParaVinculo(List<Long> ids) {
        Map<Long, Material> encontrados = materiais.travarParaVinculo(ids).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity()));

        for (Long id : ids) {
            Material material = encontrados.get(id);
            if (material == null) {
                throw new RecursoNaoEncontradoException("Material não encontrado.");
            }
            material.exigirAtivo();
        }

        return encontrados;
    }

    @Transactional
    public Material renomear(Long id, String nome) {
        Material material = materiais.buscarParaAtualizar(id);
        material.renomear(nome);
        return material;
    }

    @Transactional
    public void remover(Long id) {
        Material material = materiais.buscarParaAtualizar(id);
        if (material.isArquivado()) return;

        if (material.getQuantidadeFisica().signum() > 0) {
            throw new RegraNegocioException("Zere o saldo do material antes de excluir.");
        }

        boolean vinculadoAPedidoAberto =
                materiais.contarVinculosPorStatus(id, STATUS_QUE_BLOQUEIAM_REMOCAO) > 0;
        if (vinculadoAPedidoAberto || materiais.temPendenciaAberta(id)) {
            throw new RegraNegocioException("O material ainda tem uma encomenda ou pendência em aberto.");
        }

        if (materiais.temHistorico(id)) {
            material.arquivar();
        } else {
            materiais.delete(material);
        }
    }
}

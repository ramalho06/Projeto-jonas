package com.example.jonas_project.material.service;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.material.repository.MaterialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MaterialService {
    private final MaterialRepository materiais;

    public MaterialService(MaterialRepository materiais) {
        this.materiais = materiais;
    }

    @Transactional
    public Material cadastrar(String nome, String unidadeMedida) {
        return materiais.save(new Material(nome, unidadeMedida));
    }

    @Transactional(readOnly = true)
    public List<Material> listar() {
        return materiais.findAllByOrderByNomeAscIdAsc();
    }

    @Transactional(readOnly = true)
    public Material buscarPorId(Long id) {
        return materiais.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Material não encontrado."));
    }

    @Transactional
    public Material renomear(Long id, String nome) {
        Material material = buscarPorId(id);
        material.renomear(nome);
        return material;
    }
}

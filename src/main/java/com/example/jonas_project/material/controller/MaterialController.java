package com.example.jonas_project.material.controller;

import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.material.dto.CriarMaterialRequest;
import com.example.jonas_project.material.dto.MaterialResponse;
import com.example.jonas_project.material.dto.RenomearMaterialRequest;
import com.example.jonas_project.material.mapper.MaterialMapper;
import com.example.jonas_project.material.service.MaterialService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/materiais")
@CheckProfile(FUNCIONARIO)
public class MaterialController {
    private final MaterialService materiais;

    public MaterialController(MaterialService materiais) {
        this.materiais = materiais;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaterialResponse cadastrar(@RequestBody CriarMaterialRequest requisicao) {
        return MaterialMapper.paraResponse(materiais.cadastrar(requisicao.nome()));
    }

    @GetMapping
    public List<MaterialResponse> listar() {
        return materiais.listar().stream()
                .map(MaterialMapper::paraResponse)
                .toList();
    }

    @PatchMapping("/{id}")
    public MaterialResponse renomear(@PathVariable Long id,
                                     @RequestBody RenomearMaterialRequest requisicao) {
        return MaterialMapper.paraResponse(materiais.renomear(id, requisicao.nome()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long id) {
        materiais.remover(id);
    }
}

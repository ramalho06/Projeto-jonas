package com.example.jonas_project.usuario.controller;

import com.example.jonas_project.auth.dto.CadastroRequest;
import com.example.jonas_project.auth.service.AutenticacaoService;
import com.example.jonas_project.common.security.CheckProfile;
import com.example.jonas_project.usuario.dto.AlterarSituacaoRequest;
import com.example.jonas_project.usuario.dto.AtualizarFuncionarioRequest;
import com.example.jonas_project.usuario.dto.UsuarioResponse;
import com.example.jonas_project.usuario.mapper.UsuarioMapper;
import com.example.jonas_project.usuario.service.UsuarioService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.ADMINISTRADOR;

@RestController
@RequestMapping("/usuarios")
@CheckProfile(ADMINISTRADOR)
public class UsuarioController {
    private final AutenticacaoService autenticacao;
    private final UsuarioService usuarios;

    public UsuarioController(AutenticacaoService autenticacao, UsuarioService usuarios) {
        this.autenticacao = autenticacao;
        this.usuarios = usuarios;
    }

    @GetMapping("/funcionarios")
    public List<UsuarioResponse> listarFuncionarios(@RequestParam(required = false) String nome,
                                                    @RequestParam(required = false) Boolean ativo) {
        return usuarios.listarFuncionarios(nome, ativo).stream().map(UsuarioMapper::paraResponse).toList();
    }

    @PatchMapping("/funcionarios/{id}")
    public UsuarioResponse atualizar(@PathVariable Long id, @RequestBody AtualizarFuncionarioRequest requisicao) {
        return UsuarioMapper.paraResponse(autenticacao.atualizarFuncionario(id, requisicao.nome(), requisicao.email()));
    }

    @PatchMapping("/funcionarios/{id}/situacao")
    public UsuarioResponse alterarSituacao(@PathVariable Long id, @RequestBody AlterarSituacaoRequest requisicao) {
        return UsuarioMapper.paraResponse(usuarios.alterarSituacaoDeFuncionario(id, requisicao.ativo()));
    }

    @PostMapping("/funcionarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrarFuncionario(@RequestBody CadastroRequest requisicao) {
        return UsuarioMapper.paraResponse(
                autenticacao.cadastrarFuncionario(requisicao.nome(), requisicao.email(), requisicao.senha()));
    }
}

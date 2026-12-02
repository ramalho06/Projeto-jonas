package com.example.jonas_project.usuario.service;

import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.example.jonas_project.common.exception.ValidacaoDominio.obrigatorio;

@Service
public class UsuarioService {
    private final UsuarioRepository usuarios;

    public UsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarFuncionarios(String nome, Boolean ativo) {
        // nome nulo vira "" para o like trazer todos sem passar texto nulo ao Postgres
        return usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, nome == null ? "" : nome.strip(), ativo);
    }

    /** Só altera contas FUNCIONARIO; o ValidadorContaJwt derruba o token de quem for desativado. */
    @Transactional
    public Usuario alterarSituacaoDeFuncionario(Long id, Boolean ativo) {
        obrigatorio(ativo, "a situação do funcionário");
        Usuario funcionario = usuarios.buscarFuncionario(id);
        if (ativo) {
            funcionario.ativar();
        } else {
            funcionario.desativar();
        }
        return funcionario;
    }
}

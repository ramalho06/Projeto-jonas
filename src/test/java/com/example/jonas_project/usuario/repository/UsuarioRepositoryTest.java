package com.example.jonas_project.usuario.repository;

import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Roda contra o PostgreSQL configurado; o @Transactional desfaz as inserções. */
@SpringBootTest
@Transactional
class UsuarioRepositoryTest {
    @Autowired
    UsuarioRepository usuarios;

    @Test
    void buscaPorPerfilFiltraNomeSemCaixaNemAcentoEAtivoOpcional() {
        String marca = "zz" + UUID.randomUUID().toString().substring(0, 8);
        Usuario ativo = salvar("Ana " + marca + " A", PerfilUsuario.FUNCIONARIO);
        Usuario inativo = salvar("Ána " + marca + " B", PerfilUsuario.FUNCIONARIO);
        inativo.desativar();
        salvar("Ana " + marca + " Cliente", PerfilUsuario.CLIENTE);
        usuarios.flush();

        assertEquals(List.of(ativo, inativo), usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, "ANA " + marca, null));
        assertEquals(List.of(ativo), usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, marca, true));
        assertEquals(List.of(ativo, inativo), usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, "anã " + marca, null));
        assertEquals(List.of(inativo), usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, marca, false));
        assertTrue(usuarios.buscarPorPerfil(PerfilUsuario.FUNCIONARIO, "", null).containsAll(List.of(ativo, inativo)));
    }

    private Usuario salvar(String nome, PerfilUsuario perfil) {
        return usuarios.save(new Usuario(nome, UUID.randomUUID() + "@example.com", "{noop}x", perfil));
    }
}

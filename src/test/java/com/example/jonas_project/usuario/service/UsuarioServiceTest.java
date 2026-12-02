package com.example.jonas_project.usuario.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UsuarioServiceTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final UsuarioService service = new UsuarioService(usuarios);

    UsuarioServiceTest() {
        when(usuarios.buscarFuncionario(any())).thenCallRealMethod();
    }

    @Test
    void desativaEReativaSomenteFuncionario() {
        Usuario funcionario = new Usuario("Bia", "bia@example.com", "{noop}x", PerfilUsuario.FUNCIONARIO);
        when(usuarios.findById(1L)).thenReturn(Optional.of(funcionario));

        assertFalse(service.alterarSituacaoDeFuncionario(1L, false).isAtivo());
        assertTrue(service.alterarSituacaoDeFuncionario(1L, true).isAtivo());
        assertThrows(DadosInvalidosException.class, () -> service.alterarSituacaoDeFuncionario(1L, null));
    }

    @Test
    void naoAlteraAdministradorNemContaInexistente() {
        Usuario admin = new Usuario("Ana", "ana@example.com", "{noop}x", PerfilUsuario.ADMINISTRADOR);
        when(usuarios.findById(2L)).thenReturn(Optional.of(admin));
        when(usuarios.findById(3L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> service.alterarSituacaoDeFuncionario(2L, false));
        assertTrue(admin.isAtivo());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.alterarSituacaoDeFuncionario(3L, false));
    }
}

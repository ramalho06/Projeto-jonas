package com.example.jonas_project.usuario.repository;

import com.example.jonas_project.common.exception.RecursoNaoEncontradoException;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Busca o nome por trecho, sem diferenciar maiúsculas nem acentos; nome vazio traz todos; ativo nulo ignora o filtro. */
    @Query("""
            select u from Usuario u
            where u.perfil = :perfil
              and lower(function('unaccent', u.nome)) like lower(concat('%', function('unaccent', :nome), '%'))
              and (:ativo is null or u.ativo = :ativo)
            order by u.nome""")
    List<Usuario> buscarPorPerfil(PerfilUsuario perfil, String nome, Boolean ativo);

    default Usuario buscarAtivo(Long id) {
        return findById(id).filter(Usuario::isAtivo)
                .orElseThrow(() -> new AccessDeniedException("A conta não está ativa."));
    }

    /** Só devolve contas FUNCIONARIO; admin, cliente ou id inexistente viram 404. */
    default Usuario buscarFuncionario(Long id) {
        return findById(id).filter(usuario -> usuario.getPerfil() == PerfilUsuario.FUNCIONARIO)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionário não encontrado."));
    }
}

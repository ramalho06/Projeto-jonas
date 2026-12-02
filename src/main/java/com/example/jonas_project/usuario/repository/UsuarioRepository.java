package com.example.jonas_project.usuario.repository;

import com.example.jonas_project.usuario.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    boolean existsByEmail(String email);

    default Usuario buscarAtivo(Long id) {
        return findById(id).filter(Usuario::isAtivo)
                .orElseThrow(() -> new AccessDeniedException("A conta não está ativa."));
    }
}

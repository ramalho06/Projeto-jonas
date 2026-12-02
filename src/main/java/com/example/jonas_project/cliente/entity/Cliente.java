package com.example.jonas_project.cliente.entity;

import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import static com.example.jonas_project.common.exception.ValidacaoDominio.texto;

@Entity
@Table(name = "clientes")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String contato;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    protected Cliente() {
    }

    public Cliente(String nome, String contato) {
        this.nome = texto(nome, "o nome do cliente", 255);
        atualizarContato(contato);
    }

    public void atualizarContato(String novoContato) {
        this.contato = texto(novoContato, "o contato do cliente", 255);
    }

    public void vincularConta(Usuario conta) {
        if (conta == null || conta.getPerfil() != PerfilUsuario.CLIENTE) {
            throw new DadosInvalidosException("A conta vinculada deve ter perfil de cliente.");
        }
        if (usuario != null) {
            throw new RegraNegocioException("O cliente já tem uma conta vinculada.");
        }
        usuario = conta;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getContato() {
        return contato;
    }

    public Usuario getUsuario() {
        return usuario;
    }
}

package com.example.jonas_project.cliente.controller;

import com.example.jonas_project.cliente.dto.ClienteResponse;
import com.example.jonas_project.cliente.dto.CriarClienteRequest;
import com.example.jonas_project.cliente.mapper.ClienteMapper;
import com.example.jonas_project.cliente.service.ClienteService;
import com.example.jonas_project.common.security.CheckProfile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.example.jonas_project.usuario.entity.PerfilUsuario.FUNCIONARIO;

@RestController
@RequestMapping("/clientes")
@CheckProfile(FUNCIONARIO)
public class ClienteController {
    private final ClienteService clientes;

    public ClienteController(ClienteService clientes) {
        this.clientes = clientes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponse cadastrar(@RequestBody CriarClienteRequest requisicao) {
        return ClienteMapper.paraResponse(clientes.cadastrar(requisicao.nome(), requisicao.contato()));
    }

    @GetMapping("/{id}")
    public ClienteResponse buscarPorId(@PathVariable Long id) {
        return ClienteMapper.paraResponse(clientes.buscarPorId(id));
    }

    @GetMapping("/listar")
    public List<ClienteResponse> listar() {
        return clientes.listar().stream()
                .map(ClienteMapper::paraResponse)
                .toList();
    }
}

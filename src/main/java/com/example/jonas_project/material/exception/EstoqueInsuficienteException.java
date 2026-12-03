package com.example.jonas_project.material.exception;

import com.example.jonas_project.common.exception.RegraNegocioException;

public class EstoqueInsuficienteException extends RegraNegocioException {
    public EstoqueInsuficienteException() {
        super("O estoque é insuficiente para todos os itens desta encomenda.");
    }
}

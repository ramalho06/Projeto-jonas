package com.example.jonas_project.common.exception;

/** O estado atual não permite a operação (estoque insuficiente, encomenda encerrada...). Vira 409. */
public class RegraNegocioException extends RuntimeException {
    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}

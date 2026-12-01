package com.example.jonas_project.common.exception;

/** Dado de entrada inválido (campo vazio, valor negativo...). Vira 400. */
public class DadosInvalidosException extends RuntimeException {
    public DadosInvalidosException(String mensagem) {
        super(mensagem);
    }

    public DadosInvalidosException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

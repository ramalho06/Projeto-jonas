package com.example.jonas_project.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Só exceções do domínio viram 4xx; qualquer outra (bug, biblioteca) segue como 500 e vai para o log. */
@RestControllerAdvice
public class TratadorErros {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail recursoNaoEncontrado(RecursoNaoEncontradoException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, erro.getMessage());
    }

    @ExceptionHandler(DadosInvalidosException.class)
    ProblemDetail dadosInvalidos(DadosInvalidosException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, erro.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail regraNegocio(RegraNegocioException erro) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, erro.getMessage());
    }
}

package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.common.exception.DadosInvalidosException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Datas da operação são interpretadas no fuso da loja, não no do servidor. */
final class CalendarioOperacao {
    private static final ZoneId FUSO = ZoneId.of("America/Fortaleza");

    private CalendarioOperacao() {
    }

    static LocalDate dia(Instant quando) {
        return LocalDate.ofInstant(quando, FUSO);
    }

    static void exigirHojeOuFuturo(LocalDate data, LocalDate hoje, String campo) {
        if (data.isBefore(hoje)) {
            throw new DadosInvalidosException(campo + " deve ser hoje ou uma data futura.");
        }
    }
}

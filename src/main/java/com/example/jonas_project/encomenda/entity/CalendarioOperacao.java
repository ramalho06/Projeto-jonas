package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.common.exception.DadosInvalidosException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Datas da operação são interpretadas no fuso da loja, não no do servidor. */
public final class CalendarioOperacao {
    private static final ZoneId FUSO = ZoneId.of("America/Fortaleza");

    private CalendarioOperacao() {
    }

    public static LocalDate dia(Instant quando) {
        return LocalDate.ofInstant(quando, FUSO);
    }

    /** Primeiro instante do dia no fuso da loja; o dia seguinte serve de limite exclusivo de um período. */
    public static Instant inicioDoDia(LocalDate dia) {
        return dia.atStartOfDay(FUSO).toInstant();
    }

    static void exigirHojeOuFuturo(LocalDate data, LocalDate hoje, String campo) {
        if (data.isBefore(hoje)) {
            throw new DadosInvalidosException(campo + " deve ser hoje ou uma data futura.");
        }
    }
}

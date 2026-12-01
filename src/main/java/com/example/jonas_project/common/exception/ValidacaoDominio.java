package com.example.jonas_project.common.exception;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class ValidacaoDominio {
    private ValidacaoDominio() {
    }

    public static String texto(String valor, String campo, int limite) {
        String resultado = texto(valor, campo);
        if (resultado.length() > limite) {
            throw new DadosInvalidosException("Informe " + campo + " com até " + limite + " caracteres.");
        }
        return resultado;
    }

    public static String texto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new DadosInvalidosException("Informe " + campo + ".");
        }
        return valor.strip();
    }

    public static <T> T obrigatorio(T valor, String campo) {
        if (valor == null) {
            throw new DadosInvalidosException("Informe " + campo + ".");
        }
        return valor;
    }

    public static BigDecimal decimalNaoNegativo(BigDecimal valor, int escala, String campo) {
        if (valor == null) {
            throw new DadosInvalidosException("Informe " + campo + ".");
        }
        if (valor.signum() < 0) {
            throw new DadosInvalidosException(campo + " deve ser maior ou igual a zero.");
        }
        String mensagem = campo + " admite até " + escala + " casas decimais.";
        try {
            if (valor.stripTrailingZeros().scale() > escala) {
                throw new DadosInvalidosException(mensagem);
            }
            return valor.setScale(escala, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException erro) {
            throw new DadosInvalidosException(mensagem, erro);
        }
    }

    public static BigDecimal decimalComPrecisao(BigDecimal valor, int precisao, int escala, String campo) {
        int digitosInteiros = precisao - escala;
        if (valor != null && valor.compareTo(BigDecimal.ONE.scaleByPowerOfTen(digitosInteiros)) >= 0) {
            throw new DadosInvalidosException(campo + " admite até " + digitosInteiros + " dígitos antes da vírgula.");
        }
        return decimalNaoNegativo(valor, escala, campo);
    }

    public static BigDecimal decimalPositivo(BigDecimal valor, int escala, String campo) {
        BigDecimal resultado = decimalNaoNegativo(valor, escala, campo);
        if (resultado.signum() == 0) {
            throw new DadosInvalidosException(campo + " deve ser maior que zero.");
        }
        return resultado;
    }
}

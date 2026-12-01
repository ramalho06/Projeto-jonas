package com.example.jonas_project.encomenda.dto;

import com.example.jonas_project.encomenda.enums.StatusEncomenda;

import java.time.LocalDate;

public record EncomendaResumoResponse(String codigo, String cliente, StatusEncomenda status,
                                     LocalDate dataSolicitada, LocalDate prazoPrometido) {
}

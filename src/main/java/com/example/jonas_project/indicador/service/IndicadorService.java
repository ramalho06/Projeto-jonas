package com.example.jonas_project.indicador.service;

import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.encomenda.entity.CalendarioOperacao;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.indicador.dto.IndicadoresResponse;
import com.example.jonas_project.indicador.repository.IndicadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class IndicadorService {
    static final int PERIODO_PADRAO_DIAS = 30;
    // as transições que o painel mostra; CADASTRADA vem da coluna cadastrada_em, que cobre encomendas antigas
    private static final EnumSet<StatusEncomenda> MUDANCAS = EnumSet.complementOf(EnumSet.of(StatusEncomenda.PENDENTE));

    private final IndicadorRepository indicadores;

    public IndicadorService(IndicadorRepository indicadores) {
        this.indicadores = indicadores;
    }

    /** Sem datas, usa os últimos 30 dias até hoje; as duas datas entram no período. */
    @Transactional(readOnly = true)
    public IndicadoresResponse consultar(LocalDate inicio, LocalDate fim, boolean administrador) {
        LocalDate ate = fim == null ? CalendarioOperacao.dia(Instant.now()) : fim;
        LocalDate de = inicio == null ? ate.minusDays(PERIODO_PADRAO_DIAS - 1) : inicio;
        if (de.isAfter(ate)) {
            throw new DadosInvalidosException("A data inicial não pode ser posterior à data final.");
        }
        Instant comeco = CalendarioOperacao.inicioDoDia(de);
        Instant limite = CalendarioOperacao.inicioDoDia(ate.plusDays(1));

        Map<StatusEncomenda, Long> mudancas = zerados(MUDANCAS);
        for (Object[] linha : indicadores.contarMudancasDeStatus(comeco, limite)) {
            // um valor desconhecido no histórico é ignorado, para não derrubar o painel inteiro
            MUDANCAS.stream().filter(status -> status.name().equals(linha[0])).findFirst()
                    .ifPresent(status -> mudancas.merge(status, numero(linha[1]), Long::sum));
        }
        Map<StatusEncomenda, Long> situacao = zerados(EnumSet.allOf(StatusEncomenda.class));
        for (Object[] linha : indicadores.contarPorStatusAtual()) {
            situacao.put((StatusEncomenda) linha[0], numero(linha[1]));
        }
        List<IndicadoresResponse.Canal> canais = indicadores.contarCanais(comeco, limite).stream()
                .map(linha -> new IndicadoresResponse.Canal((CanalOrigem) linha[0], numero(linha[1])))
                .toList();

        return new IndicadoresResponse(de, ate, indicadores.contarCadastradas(comeco, limite), mudancas, situacao,
                canais, administrador ? valores(comeco, limite) : null);
    }

    private IndicadoresResponse.Valores valores(Instant comeco, Instant limite) {
        Object[] vendido = indicadores.somarVendido(comeco, limite);
        BigDecimal total = ((BigDecimal) vendido[0]).setScale(2, RoundingMode.UNNECESSARY);
        long pedidos = numero(vendido[1]);
        BigDecimal medio = pedidos == 0 ? null : total.divide(BigDecimal.valueOf(pedidos), 2, RoundingMode.HALF_EVEN);
        return new IndicadoresResponse.Valores(total,
                indicadores.somarRecebido(comeco, limite).setScale(2, RoundingMode.UNNECESSARY), medio);
    }

    private static Map<StatusEncomenda, Long> zerados(EnumSet<StatusEncomenda> chaves) {
        Map<StatusEncomenda, Long> mapa = new LinkedHashMap<>();
        chaves.forEach(status -> mapa.put(status, 0L));
        return mapa;
    }

    private static long numero(Object valor) {
        return ((Number) valor).longValue();
    }
}

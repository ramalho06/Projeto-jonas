package com.example.jonas_project.encomenda.entity;

import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.ModalidadeEntrega;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.enums.StatusSolicitacaoAlteracao;
import com.example.jonas_project.encomenda.enums.TipoEventoEncomenda;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.material.entity.Material;
import com.example.jonas_project.pagamento.enums.FormaPagamento;
import com.example.jonas_project.pagamento.entity.Pagamento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EncomendaTest {
    private static final Instant CADASTRO = Instant.parse("2026-11-12T12:00:00Z");
    private static final Instant APROVACAO = CADASTRO.plusSeconds(60);
    private static final Instant ALTERACAO = APROVACAO.plusSeconds(60);
    private static final LocalDate PRAZO = LocalDate.of(2026, 11, 30);
    private static final LocalDate INICIO_PLANEJADO = LocalDate.of(2026, 11, 25);
    private static final LocalDate LIMITE_ALTERACAO = LocalDate.of(2026, 11, 24);
    private static final Usuario RESPONSAVEL = new Usuario("Rita", "rita@example.com", "hash-de-teste",
            PerfilUsuario.ADMINISTRADOR);

    @Test
    void iniciaPendenteComUmItemEAceitaOutroItem() {
        Encomenda encomenda = novaEncomenda();
        assertEquals(StatusEncomenda.PENDENTE, encomenda.getStatus());
        assertEquals(1, encomenda.getItens().size());

        ItemEncomenda caneca = new ItemEncomenda("Caneca", 5, "Logotipo azul", List.of());
        encomenda.adicionarItem(caneca);

        assertEquals(2, encomenda.getItens().size());
        assertEquals("Caneca", encomenda.getItens().getLast().getTipoProduto());
        assertSame(caneca, encomenda.getItens().getLast());
        encomenda.alterarItem(caneca, new ItemEncomenda("Caneca", 6, "Logotipo azul", List.of()));
        assertEquals(6, caneca.getQuantidade());
        assertThrows(RegraNegocioException.class, () -> novaEncomenda().adicionarItem(caneca));
        assertThrows(UnsupportedOperationException.class, () -> encomenda.getItens().clear());
    }

    @Test
    void rejeitaItemComQuantidadeInvalida() {
        assertThrows(DadosInvalidosException.class,
                () -> new ItemEncomenda("Caneca", 0, "Logotipo azul", List.of()));
    }

    @Test
    void exigeJustificativaAntesDeReprovar() {
        Encomenda encomenda = novaEncomenda();

        assertThrows(DadosInvalidosException.class, () -> encomenda.reprovar(RESPONSAVEL, " ", APROVACAO));
        assertEquals(StatusEncomenda.PENDENTE, encomenda.getStatus());
        assertNull(encomenda.getMotivoReprovacao());
    }

    @Test
    void cadaTransicaoDeStatusGravaEventoComStatusAnteriorENovo() {
        Encomenda encomenda = encomendaAprovada();
        encomenda.confirmarCiencia(0, RESPONSAVEL, ALTERACAO);
        encomenda.conferirMateriais(RESPONSAVEL, ALTERACAO);
        encomenda.iniciarProducao(RESPONSAVEL, ALTERACAO);
        encomenda.marcarPronta(RESPONSAVEL, ALTERACAO);
        encomenda.registrarEntrega(RESPONSAVEL, ALTERACAO, ModalidadeEntrega.RETIRADA, new BigDecimal("100"));

        List<HistoricoEncomenda> eventos = encomenda.getHistorico();
        assertEquals(List.of(TipoEventoEncomenda.CADASTRADA, TipoEventoEncomenda.STATUS_ALTERADO,
                TipoEventoEncomenda.STATUS_ALTERADO, TipoEventoEncomenda.STATUS_ALTERADO, TipoEventoEncomenda.ENTREGUE),
                eventos.stream().map(HistoricoEncomenda::getOperacao).toList());
        assertNull(eventos.getFirst().getDadosAnteriores());
        assertEquals(List.of("PENDENTE", "APROVADA", "EM_PRODUCAO", "PRONTA", "ENTREGUE"),
                eventos.stream().map(evento -> evento.getDadosNovos().get("status")).toList());
        assertEquals(List.of("PENDENTE", "APROVADA", "EM_PRODUCAO", "PRONTA"),
                eventos.stream().skip(1).map(evento -> evento.getDadosAnteriores().get("status")).toList());
        assertEquals(List.of(CADASTRO, APROVACAO, ALTERACAO, ALTERACAO, ALTERACAO),
                eventos.stream().map(HistoricoEncomenda::getOcorridaEm).toList());
        assertTrue(eventos.stream().allMatch(evento -> evento.getAutor() == RESPONSAVEL && evento.isVisivelAoCliente()));
    }

    @Test
    void soCancelaEncomendaAprovadaESoEntregaEncomendaPronta() {
        Encomenda pendente = novaEncomenda();
        assertThrows(RegraNegocioException.class, () -> pendente.cancelar(RESPONSAVEL, "Desistência", APROVACAO));
        assertEquals(StatusEncomenda.PENDENTE, pendente.getStatus());

        Encomenda aprovada = encomendaAprovada();
        assertThrows(RegraNegocioException.class, () ->
                aprovada.registrarEntrega(RESPONSAVEL, ALTERACAO, ModalidadeEntrega.RETIRADA, new BigDecimal("100")));
        assertNull(aprovada.getEntregueEm());
    }

    @Test
    void reprovacaoGravaEventoSemExporOMotivoAoCliente() {
        Encomenda encomenda = novaEncomenda();

        encomenda.reprovar(RESPONSAVEL, "Prazo inviável", APROVACAO);

        HistoricoEncomenda registro = encomenda.getHistorico().getLast();
        assertEquals(TipoEventoEncomenda.STATUS_ALTERADO, registro.getOperacao());
        assertEquals(Map.of("status", "PENDENTE"), registro.getDadosAnteriores());
        assertEquals(Map.of("status", "REPROVADA"), registro.getDadosNovos());
        assertTrue(registro.isVisivelAoCliente());
        assertNull(registro.getJustificativa());
        assertEquals("Prazo inviável", encomenda.getMotivoReprovacao());
    }

    @Test
    void impedeMudancasDiretasDepoisDaReprovacao() {
        Encomenda encomenda = novaEncomenda();

        encomenda.reprovar(RESPONSAVEL, "Prazo inviável", APROVACAO);

        assertEquals(StatusEncomenda.REPROVADA, encomenda.getStatus());
        assertEquals("Prazo inviável", encomenda.getMotivoReprovacao());
        assertThrows(RegraNegocioException.class, () -> encomenda.reprovar(RESPONSAVEL, "Outro motivo", APROVACAO));
        assertThrows(RegraNegocioException.class,
                () -> encomenda.adicionarItem(item("Logotipo azul")));
        assertEquals(1, encomenda.getItens().size());
    }

    @Test
    void aplicaAlteracaoAposConcordanciaRegistraHistoricoEExigeNovaCiencia() {
        Encomenda encomenda = encomendaAprovada();
        ItemEncomenda item = encomenda.getItens().getFirst();
        encomenda.confirmarCiencia(0, RESPONSAVEL, APROVACAO);
        encomenda.conferirMateriais(RESPONSAVEL, APROVACAO);
        SolicitacaoAlteracao solicitacao = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.WHATSAPP,
                ALTERACAO, new BigDecimal("120"), null, item, 12, "Nome em azul");
        solicitacao.autorizar(RESPONSAVEL, "Personalização atualizada", ALTERACAO);

        assertThrows(RegraNegocioException.class,
                () -> encomenda.aplicarAlteracao(solicitacao, ALTERACAO, BigDecimal.ZERO));
        assertEquals(new BigDecimal("100.00"), encomenda.precoTotal());
        assertEquals("Nome da cliente em dourado", item.getPersonalizacao());
        assertTrue(eventos(encomenda, TipoEventoEncomenda.ALTERACAO_APROVADA).isEmpty());

        solicitacao.confirmarConcordancia(ALTERACAO);
        encomenda.aplicarAlteracao(solicitacao, ALTERACAO, BigDecimal.ZERO);

        assertSame(item, encomenda.getItens().getFirst());
        assertEquals(12, item.getQuantidade());
        assertEquals("Nome em azul", item.getPersonalizacao());
        assertEquals(new BigDecimal("120.00"), encomenda.precoTotal());
        assertEquals(PRAZO, encomenda.getPrazoPrometido());
        assertEquals(StatusSolicitacaoAlteracao.APLICADA, solicitacao.getStatus());
        HistoricoEncomenda registro = eventos(encomenda, TipoEventoEncomenda.ALTERACAO_APROVADA).getFirst();
        assertSame(RESPONSAVEL, registro.getAutor());
        // só os campos que mudaram, mais o número do item alterado
        assertEquals(List.of("precoTotal", "aprovadaEm", "cienciaEm", "materiaisConferidosEm", "item", "quantidade",
                "personalizacao"), List.copyOf(registro.getDadosAnteriores().keySet()));
        assertEquals("100.00", registro.getDadosAnteriores().get("precoTotal"));
        assertEquals("120.00", registro.getDadosNovos().get("precoTotal"));
        assertEquals(APROVACAO.toString(), registro.getDadosAnteriores().get("cienciaEm"));
        assertNull(registro.getDadosNovos().get("cienciaEm"));
        assertEquals(1, registro.getDadosNovos().get("item"));
        assertEquals(10, registro.getDadosAnteriores().get("quantidade"));
        assertEquals(12, registro.getDadosNovos().get("quantidade"));
        assertEquals("Nome da cliente em dourado", registro.getDadosAnteriores().get("personalizacao"));
        assertEquals("Nome em azul", registro.getDadosNovos().get("personalizacao"));
        assertFalse(registro.isVisivelAoCliente());

        encomenda.conferirMateriais(RESPONSAVEL, ALTERACAO);
        assertThrows(RegraNegocioException.class, () -> encomenda.iniciarProducao(RESPONSAVEL, ALTERACAO));
        assertThrows(RegraNegocioException.class, () -> encomenda.confirmarCiencia(0, RESPONSAVEL, ALTERACAO));

        encomenda.confirmarCiencia(1, RESPONSAVEL, ALTERACAO);
        encomenda.iniciarProducao(RESPONSAVEL, ALTERACAO);
        assertEquals(StatusEncomenda.EM_PRODUCAO, encomenda.getStatus());

        encomenda.marcarPronta(RESPONSAVEL, ALTERACAO);
        assertThrows(RegraNegocioException.class, () ->
                encomenda.registrarEntrega(RESPONSAVEL, ALTERACAO, ModalidadeEntrega.RETIRADA, new BigDecimal("119.99")));
        assertNull(encomenda.getEntregueEm());
        encomenda.registrarEntrega(RESPONSAVEL, ALTERACAO, ModalidadeEntrega.RETIRADA, new BigDecimal("120.00"));
        assertEquals(StatusEncomenda.ENTREGUE, encomenda.getStatus());
        assertEquals(ALTERACAO, encomenda.getEntregueEm());
        assertEquals(ModalidadeEntrega.RETIRADA, encomenda.getModalidadeEntrega());
        assertSame(RESPONSAVEL, encomenda.getEntregaRegistradaPor());
    }

    @Test
    void rejeitaLimiteDeAlteracaoPosteriorAoInicioPlanejado() {
        Encomenda encomenda = novaEncomenda();

        assertThrows(DadosInvalidosException.class, () ->
                encomenda.aprovar(new BigDecimal("100"), BigDecimal.ZERO, PRAZO,
                        INICIO_PLANEJADO, LocalDate.of(2026, 11, 26), RESPONSAVEL, APROVACAO));
        assertEquals(StatusEncomenda.PENDENTE, encomenda.getStatus());
        assertNull(encomenda.getAprovadaEm());
    }

    @Test
    void rejeitaInicioPlanejadoDepoisDoPrazoPrometido() {
        Encomenda encomenda = novaEncomenda();

        DadosInvalidosException erro = assertThrows(DadosInvalidosException.class,
                () -> encomenda.aprovar(new BigDecimal("100"), BigDecimal.ZERO, PRAZO,
                        PRAZO.plusDays(1), LIMITE_ALTERACAO, RESPONSAVEL, APROVACAO));
        assertTrue(erro.getMessage().contains("prazo prometido"));
        assertEquals(StatusEncomenda.PENDENTE, encomenda.getStatus());
    }

    @Test
    void cadastroAceitaHojeERejeitaDataSolicitadaNoPassado() {
        LocalDate hoje = LocalDate.of(2026, 11, 12);
        Cliente cliente = new Cliente("Ana", "ana@example.com");

        assertThrows(DadosInvalidosException.class, () -> new Encomenda("ENC-001", cliente, RESPONSAVEL,
                CanalOrigem.WHATSAPP, hoje.minusDays(1), CADASTRO, item("Nome em dourado")));

        Encomenda encomenda = new Encomenda("ENC-002", cliente, RESPONSAVEL,
                CanalOrigem.WHATSAPP, hoje, CADASTRO, item("Nome em dourado"));
        assertEquals(hoje, encomenda.getDataSolicitada());
    }

    @Test
    void aprovacaoAceitaHojeERejeitaQualquerDataNoPassado() {
        Encomenda encomenda = novaEncomenda();
        LocalDate hoje = LocalDate.of(2026, 11, 12);
        LocalDate ontem = hoje.minusDays(1);
        Instant aprovacaoNoFimDoDia = Instant.parse("2026-11-13T02:59:59Z");
        BigDecimal preco = new BigDecimal("100");

        assertThrows(DadosInvalidosException.class, () -> encomenda.aprovar(preco, BigDecimal.ZERO,
                ontem, hoje, hoje, RESPONSAVEL, aprovacaoNoFimDoDia));
        assertThrows(DadosInvalidosException.class, () -> encomenda.aprovar(preco, BigDecimal.ZERO,
                hoje, ontem, hoje, RESPONSAVEL, aprovacaoNoFimDoDia));
        assertThrows(DadosInvalidosException.class, () -> encomenda.aprovar(preco, BigDecimal.ZERO,
                hoje, hoje, ontem, RESPONSAVEL, aprovacaoNoFimDoDia));
        assertEquals(StatusEncomenda.PENDENTE, encomenda.getStatus());

        encomenda.aprovar(preco, BigDecimal.ZERO, hoje, hoje, hoje, RESPONSAVEL, aprovacaoNoFimDoDia);
        assertEquals(StatusEncomenda.APROVADA, encomenda.getStatus());
    }

    @Test
    void solicitacaoRejeitaPrazoPropostoNoPassado() {
        Encomenda encomenda = encomendaAprovada();

        assertThrows(DadosInvalidosException.class, () -> encomenda.solicitarAlteracao(
                RESPONSAVEL, CanalOrigem.TELEFONE, ALTERACAO, null, LocalDate.of(2026, 11, 11), null, null, null));
    }

    @Test
    void consomeMaterialReservadoSemDescontarDisponibilidadeDuasVezes() {
        Material material = new Material("Caixa", "un");
        material.registrarEntrada(new BigDecimal("10"), RESPONSAVEL, CADASTRO);
        var reserva = material.reservar(novaEncomenda(), new BigDecimal("3"), RESPONSAVEL, APROVACAO);
        assertEquals(new BigDecimal("7.000"), material.saldoDisponivel());

        material.consumir(reserva, new BigDecimal("3"), RESPONSAVEL, ALTERACAO);
        assertEquals(new BigDecimal("7.000"), material.getQuantidadeFisica());
        assertEquals(new BigDecimal("0.000"), material.getQuantidadeReservada());
        assertEquals(new BigDecimal("7.000"), material.saldoDisponivel());
    }

    @Test
    void estornoPreservaORecebimentoOriginalEZeraSeuValorValido() {
        Pagamento pagamento = new Pagamento(novaEncomenda(), "op-1", new BigDecimal("50"), FormaPagamento.PIX,
                RESPONSAVEL, APROVACAO, new BigDecimal("100"));

        pagamento.estornar(RESPONSAVEL, "Lançamento incorreto", ALTERACAO);
        assertEquals(new BigDecimal("50.00"), pagamento.getValor());
        assertEquals(new BigDecimal("0.00"), pagamento.valorValido());
        assertEquals(ALTERACAO, pagamento.getEstornadoEm());
        assertSame(RESPONSAVEL, pagamento.getEstornadoPor());
        assertEquals("Lançamento incorreto", pagamento.getJustificativaEstorno());
        assertThrows(RegraNegocioException.class,
                () -> pagamento.estornar(RESPONSAVEL, "Segunda tentativa", ALTERACAO));
    }

    @Test
    void registraRecusaSemMudarEncomenda() {
        Encomenda encomenda = encomendaAprovada();
        SolicitacaoAlteracao solicitacao = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.TELEFONE,
                ALTERACAO, null, PRAZO.plusDays(1), null, null, null);

        solicitacao.rejeitar(RESPONSAVEL, "Prazo indisponível", ALTERACAO);

        assertEquals(StatusSolicitacaoAlteracao.REJEITADA, solicitacao.getStatus());
        assertEquals("Prazo indisponível", solicitacao.getJustificativa());
        assertSame(RESPONSAVEL, solicitacao.getAnalisadaPor());
        HistoricoEncomenda registro = eventos(encomenda, TipoEventoEncomenda.ALTERACAO_REJEITADA).getFirst();
        assertEquals("PENDENTE", registro.getDadosAnteriores().get("status"));
        assertEquals("REJEITADA", registro.getDadosNovos().get("status"));
        assertEquals("Prazo indisponível", registro.getJustificativa());
        assertSame(RESPONSAVEL, registro.getAutor());
        assertEquals(PRAZO, encomenda.getPrazoPrometido());
        assertThrows(RegraNegocioException.class,
                () -> encomenda.aplicarAlteracao(solicitacao, ALTERACAO, BigDecimal.ZERO));
    }

    @Test
    void impedeAplicacaoDePedidoDeAlteracaoDesatualizado() {
        Encomenda encomenda = encomendaAprovada();
        ItemEncomenda item = encomenda.getItens().getFirst();
        SolicitacaoAlteracao primeira = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.TELEFONE, ALTERACAO,
                null, null, item, 11, null);
        SolicitacaoAlteracao segunda = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.TELEFONE, ALTERACAO,
                null, null, item, 13, null);
        primeira.autorizar(RESPONSAVEL, "Aceita", ALTERACAO);
        segunda.autorizar(RESPONSAVEL, "Aceita", ALTERACAO);
        encomenda.aplicarAlteracao(primeira, ALTERACAO, BigDecimal.ZERO);

        assertThrows(RegraNegocioException.class,
                () -> encomenda.aplicarAlteracao(segunda, ALTERACAO, BigDecimal.ZERO));
        assertEquals(11, item.getQuantidade());
        assertEquals(1, eventos(encomenda, TipoEventoEncomenda.ALTERACAO_APROVADA).size());

        encomenda.conferirMateriais(RESPONSAVEL, ALTERACAO);
        encomenda.confirmarCiencia(1, RESPONSAVEL, ALTERACAO);
        encomenda.iniciarProducao(RESPONSAVEL, ALTERACAO);

        assertEquals(StatusEncomenda.EM_PRODUCAO, encomenda.getStatus());
        assertEquals(StatusSolicitacaoAlteracao.EXPIRADA, segunda.getStatus());
        assertEquals(1, eventos(encomenda, TipoEventoEncomenda.ALTERACAO_EXPIRADA).size());
    }

    @Test
    void prazoVigenteBloqueiaProducaoAteAExpiracao() {
        Encomenda encomenda = encomendaAprovada();
        SolicitacaoAlteracao solicitacao = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.TELEFONE,
                ALTERACAO, null, PRAZO.plusDays(1), null, null, null);
        encomenda.conferirMateriais(RESPONSAVEL, ALTERACAO);
        encomenda.confirmarCiencia(0, RESPONSAVEL, ALTERACAO);

        Instant inicioDoDiaSeguinte = Instant.parse("2026-11-25T03:00:00Z");
        assertThrows(RegraNegocioException.class,
                () -> encomenda.iniciarProducao(RESPONSAVEL, inicioDoDiaSeguinte.minusSeconds(1)));
        assertTrue(eventos(encomenda, TipoEventoEncomenda.ALTERACAO_EXPIRADA).isEmpty());
        encomenda.iniciarProducao(RESPONSAVEL, inicioDoDiaSeguinte);
        assertEquals(StatusSolicitacaoAlteracao.EXPIRADA, solicitacao.getStatus());
        assertEquals(1, eventos(encomenda, TipoEventoEncomenda.ALTERACAO_EXPIRADA).size());
    }

    @Test
    void limitePodeCoincidirComADataLocalDoInicioPlanejado() {
        Encomenda encomenda = novaEncomenda();
        LocalDate inicioPlanejado = LIMITE_ALTERACAO;

        assertThrows(DadosInvalidosException.class, () -> encomenda.aprovar(new BigDecimal("100"),
                BigDecimal.ZERO, PRAZO, inicioPlanejado, LIMITE_ALTERACAO.plusDays(1), RESPONSAVEL, APROVACAO));

        encomenda.aprovar(new BigDecimal("100"), BigDecimal.ZERO, PRAZO,
                inicioPlanejado, LIMITE_ALTERACAO, RESPONSAVEL, APROVACAO);
        assertEquals(LIMITE_ALTERACAO, encomenda.getLimiteAlteracao());
    }

    @Test
    void cancelamentoRegistraAutorDataEEncerraPendencias() {
        Encomenda encomenda = encomendaAprovada();
        SolicitacaoAlteracao solicitacao = encomenda.solicitarAlteracao(RESPONSAVEL, CanalOrigem.TELEFONE,
                ALTERACAO, null, PRAZO.plusDays(1), null, null, null);
        ImpedimentoProducao impedimento = encomenda.registrarImpedimento("Falta material", RESPONSAVEL, ALTERACAO);

        encomenda.cancelar(RESPONSAVEL, "Desistência do cliente", ALTERACAO);

        assertEquals(StatusEncomenda.CANCELADA, encomenda.getStatus());
        assertEquals(StatusSolicitacaoAlteracao.CANCELADA, solicitacao.getStatus());
        assertTrue(!impedimento.estaAberto());
        assertNull(impedimento.getResolvidoEm());
        HistoricoEncomenda registro = encomenda.getHistorico().getLast();
        assertEquals(TipoEventoEncomenda.CANCELADA, registro.getOperacao());
        assertSame(RESPONSAVEL, registro.getAutor());
        assertEquals(ALTERACAO, registro.getOcorridaEm());
        assertEquals(Map.of("status", "APROVADA"), registro.getDadosAnteriores());
        assertEquals(Map.of("status", "CANCELADA"), registro.getDadosNovos());
        assertNull(registro.getJustificativa());
        assertEquals("Desistência do cliente", encomenda.getMotivoCancelamento());
    }

    @Test
    void casasDecimaisExcedentesSaoErrosDeValidacao() {
        Encomenda encomenda = novaEncomenda();
        DadosInvalidosException preco = assertThrows(DadosInvalidosException.class, () ->
                encomenda.aprovar(new BigDecimal("100.005"), BigDecimal.ZERO, PRAZO,
                        INICIO_PLANEJADO, LIMITE_ALTERACAO, RESPONSAVEL, APROVACAO));
        assertTrue(preco.getMessage().contains("preço bruto"));

        Material fita = new Material("Fita", "m");
        DadosInvalidosException estoque = assertThrows(DadosInvalidosException.class,
                () -> fita.registrarEntrada(new BigDecimal("0.0005"), RESPONSAVEL, ALTERACAO));
        assertTrue(estoque.getMessage().contains("quantidade de entrada"));
        fita.registrarEntrada(new BigDecimal("1.5000"), RESPONSAVEL, ALTERACAO);
        assertEquals(new BigDecimal("1.500"), fita.getQuantidadeFisica());
    }

    private static List<HistoricoEncomenda> eventos(Encomenda encomenda, TipoEventoEncomenda tipo) {
        return encomenda.getHistorico().stream().filter(evento -> evento.getOperacao() == tipo).toList();
    }

    private Encomenda encomendaAprovada() {
        Encomenda encomenda = novaEncomenda();
        encomenda.aprovar(new BigDecimal("100"), BigDecimal.ZERO, PRAZO,
                INICIO_PLANEJADO, LIMITE_ALTERACAO, RESPONSAVEL, APROVACAO);
        return encomenda;
    }

    private Encomenda novaEncomenda() {
        return new Encomenda("ENC-001", new Cliente("Ana", "ana@example.com"), RESPONSAVEL,
                CanalOrigem.WHATSAPP, PRAZO, CADASTRO, item("Nome da cliente em dourado"));
    }

    private ItemEncomenda item(String personalizacao) {
        return new ItemEncomenda("Caixa", 10, personalizacao, List.of());
    }
}

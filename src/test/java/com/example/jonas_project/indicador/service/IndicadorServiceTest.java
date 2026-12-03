package com.example.jonas_project.indicador.service;

import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.cliente.repository.ClienteRepository;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.StatusEncomenda;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.indicador.dto.IndicadoresResponse;
import com.example.jonas_project.pagamento.entity.Pagamento;
import com.example.jonas_project.pagamento.enums.FormaPagamento;
import com.example.jonas_project.pagamento.repository.PagamentoRepository;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Roda contra o PostgreSQL configurado; o @Transactional desfaz as inserções.
 * Os dados ficam em 2031, onde não há encomendas reais, para que as contagens do período sejam exatas.
 */
@SpringBootTest
@Transactional
class IndicadorServiceTest {
    private static final LocalDate DIA = LocalDate.of(2031, 3, 10);

    @Autowired
    IndicadorService service;

    @Autowired
    EncomendaRepository encomendas;

    @Autowired
    PagamentoRepository pagamentos;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ClienteRepository clientes;

    @Autowired
    EntityManager banco;

    private Usuario autor;
    private Cliente cliente;
    private Encomenda vendida;

    @BeforeEach
    void prepararDados() {
        autor = usuarios.save(new Usuario("Rita", UUID.randomUUID() + "@example.com", "{noop}x",
                PerfilUsuario.FUNCIONARIO));
        cliente = clientes.save(new Cliente("Ana", "ana@example.com"));

        // 23h30 de 09/03 em Fortaleza já é 10/03 em UTC: deve contar no dia 09
        encomenda(Instant.parse("2031-03-10T02:30:00Z"), CanalOrigem.INSTAGRAM);

        vendida = encomenda(Instant.parse("2031-03-10T12:00:00Z"), CanalOrigem.WHATSAPP);
        aprovar(vendida, "300", Instant.parse("2031-03-10T13:00:00Z"));
        pagamentos.save(new Pagamento(vendida, "pix-1", new BigDecimal("100"), FormaPagamento.PIX, autor,
                Instant.parse("2031-03-10T14:00:00Z"), vendida.precoTotal()));

        Encomenda cancelada = encomenda(Instant.parse("2031-03-10T12:30:00Z"), CanalOrigem.WHATSAPP);
        aprovar(cancelada, "150", Instant.parse("2031-03-10T13:30:00Z"));
        cancelada.cancelar(autor, "Desistência", Instant.parse("2031-03-10T15:00:00Z"));
        encomendas.flush();
    }

    @Test
    void contaOPeriodoNoFusoDaLojaEIgnoraCanceladasNoValorVendido() {
        IndicadoresResponse dia = service.consultar(DIA, DIA, true);

        assertEquals(2, dia.cadastradas());
        assertEquals(2, dia.mudancasDeStatus().get(StatusEncomenda.APROVADA));
        assertEquals(1, dia.mudancasDeStatus().get(StatusEncomenda.CANCELADA));
        assertEquals(0, dia.mudancasDeStatus().get(StatusEncomenda.ENTREGUE));
        assertEquals(List.of(new IndicadoresResponse.Canal(CanalOrigem.WHATSAPP, 2)), dia.canais());
        assertEquals(new BigDecimal("300.00"), dia.valores().vendido());
        assertEquals(new BigDecimal("100.00"), dia.valores().recebido());
        assertEquals(new BigDecimal("300.00"), dia.valores().valorMedioPorPedido());

        IndicadoresResponse vespera = service.consultar(DIA.minusDays(1), DIA.minusDays(1), true);
        assertEquals(1, vespera.cadastradas());
        assertEquals(List.of(new IndicadoresResponse.Canal(CanalOrigem.INSTAGRAM, 1)), vespera.canais());
        assertEquals(BigDecimal.ZERO.setScale(2), vespera.valores().vendido());
        assertNull(vespera.valores().valorMedioPorPedido());
    }

    @Test
    void escondeValoresDeQuemNaoEAdministradorEUsaTrintaDiasPorPadrao() {
        assertNull(service.consultar(DIA, DIA, false).valores());

        IndicadoresResponse padrao = service.consultar(null, DIA, false);
        assertEquals(DIA.minusDays(29), padrao.inicio());
        assertEquals(3, padrao.cadastradas());

        assertThrows(DadosInvalidosException.class, () -> service.consultar(DIA, DIA.minusDays(1), true));
    }

    @Test
    void contaCancelamentoAntigoGravadoComoTexto() {
        // formato que a V10 deu aos cancelamentos gravados antes da auditoria
        banco.createNativeQuery("""
                        insert into historicos_encomenda (visivel_ao_cliente, encomenda_id, ocorrida_em, dados_novos, operacao)
                        values (false, :id, :quando, cast('{"texto": "CANCELADA"}' as jsonb), 'CANCELADA')""")
                .setParameter("id", vendida.getId()).setParameter("quando", Instant.parse("2031-03-10T16:00:00Z"))
                .executeUpdate();

        assertEquals(2, service.consultar(DIA, DIA, false).mudancasDeStatus().get(StatusEncomenda.CANCELADA));
    }

    private Encomenda encomenda(Instant cadastradaEm, CanalOrigem canal) {
        return encomendas.save(new Encomenda("ENC-" + UUID.randomUUID(), cliente, autor, canal,
                LocalDate.of(2031, 3, 20), cadastradaEm, new ItemEncomenda("Caixa", 1, "Nome", List.of())));
    }

    private void aprovar(Encomenda encomenda, String preco, Instant quando) {
        encomenda.aprovar(new BigDecimal(preco), BigDecimal.ZERO, LocalDate.of(2031, 3, 25),
                LocalDate.of(2031, 3, 20), LocalDate.of(2031, 3, 15), autor, quando);
    }
}

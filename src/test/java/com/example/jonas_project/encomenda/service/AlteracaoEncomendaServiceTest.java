package com.example.jonas_project.encomenda.service;

import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.cliente.repository.ClienteRepository;
import com.example.jonas_project.common.exception.DadosInvalidosException;
import com.example.jonas_project.common.exception.RegraNegocioException;
import com.example.jonas_project.encomenda.dto.SolicitacaoAlteracaoResponse;
import com.example.jonas_project.encomenda.dto.SolicitarAlteracaoRequest;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.StatusSolicitacaoAlteracao;
import com.example.jonas_project.encomenda.enums.TipoEventoEncomenda;
import com.example.jonas_project.encomenda.repository.EncomendaRepository;
import com.example.jonas_project.pagamento.entity.Pagamento;
import com.example.jonas_project.pagamento.enums.FormaPagamento;
import com.example.jonas_project.pagamento.repository.PagamentoRepository;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Roda contra o PostgreSQL configurado; o @Transactional desfaz as inserções. */
@SpringBootTest
@Transactional
class AlteracaoEncomendaServiceTest {
    @Autowired
    AlteracaoEncomendaService alteracoes;

    @Autowired
    EncomendaRepository encomendas;

    @Autowired
    PagamentoRepository pagamentos;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ClienteRepository clientes;

    private Usuario autor;
    private Encomenda encomenda;

    @BeforeEach
    void prepararEncomendaAprovada() {
        autor = usuarios.save(new Usuario("Rita", UUID.randomUUID() + "@example.com", "{noop}x",
                PerfilUsuario.FUNCIONARIO));
        encomenda = novaEncomenda();
    }

    @Test
    void mudancaDePrecoPassaPelaConcordanciaEAtualizaAEncomenda() {
        SolicitacaoAlteracaoResponse pedido = alteracoes.solicitar(encomenda.getCodigo(),
                new SolicitarAlteracaoRequest(CanalOrigem.WHATSAPP, new BigDecimal("150"), null, null, null, null),
                autor.getId());
        assertEquals(StatusSolicitacaoAlteracao.PENDENTE, pedido.status());

        assertEquals(StatusSolicitacaoAlteracao.AGUARDANDO_CONCORDANCIA, alteracoes.autorizar(encomenda.getCodigo(),
                pedido.id(), "Cliente pediu mais itens na caixa", autor.getId()).status());
        // sem a concordância do cliente, a alteração de preço não pode ser aplicada
        assertThrows(RegraNegocioException.class, () -> alteracoes.aplicar(encomenda.getCodigo(), pedido.id()));
        assertEquals(StatusSolicitacaoAlteracao.AUTORIZADA,
                alteracoes.registrarConcordancia(encomenda.getCodigo(), pedido.id()).status());

        SolicitacaoAlteracaoResponse aplicada = alteracoes.aplicar(encomenda.getCodigo(), pedido.id());

        assertEquals(StatusSolicitacaoAlteracao.APLICADA, aplicada.status());
        assertEquals(new BigDecimal("150.00"), encomenda.precoTotal());
        assertEquals(1, encomenda.getNumeroAlteracoes());
        assertEquals(TipoEventoEncomenda.ALTERACAO_APROVADA, encomenda.getHistorico().getLast().getOperacao());
        assertEquals(List.of(aplicada), alteracoes.listar(encomenda.getCodigo()));
    }

    @Test
    void mudancaDeItemSemPrecoNemPrazoDispensaConcordancia() {
        ItemEncomenda item = encomenda.getItens().getFirst();
        SolicitacaoAlteracaoResponse pedido = alteracoes.solicitar(encomenda.getCodigo(),
                new SolicitarAlteracaoRequest(CanalOrigem.TELEFONE, null, null, item.getId(), 3, null), autor.getId());

        assertEquals(StatusSolicitacaoAlteracao.AUTORIZADA,
                alteracoes.autorizar(encomenda.getCodigo(), pedido.id(), "Material disponível", autor.getId()).status());
        alteracoes.aplicar(encomenda.getCodigo(), pedido.id());
        assertEquals(3, item.getQuantidade());
    }

    @Test
    void rejeitaItemDeOutraEncomendaEPrecoAbaixoDoQueJaFoiPago() {
        Long itemDeOutraEncomenda = novaEncomenda().getItens().getFirst().getId();
        assertThrows(DadosInvalidosException.class, () -> alteracoes.solicitar(encomenda.getCodigo(),
                new SolicitarAlteracaoRequest(CanalOrigem.TELEFONE, null, null, itemDeOutraEncomenda, 3, null),
                autor.getId()));

        pagamentos.save(new Pagamento(encomenda, "pix-1", new BigDecimal("80"), FormaPagamento.PIX, autor,
                Instant.now(), encomenda.precoTotal()));
        SolicitacaoAlteracaoResponse pedido = alteracoes.solicitar(encomenda.getCodigo(),
                new SolicitarAlteracaoRequest(CanalOrigem.WHATSAPP, new BigDecimal("50"), null, null, null, null),
                autor.getId());
        alteracoes.autorizar(encomenda.getCodigo(), pedido.id(), "Desconto combinado", autor.getId());
        alteracoes.registrarConcordancia(encomenda.getCodigo(), pedido.id());

        assertThrows(RegraNegocioException.class, () -> alteracoes.aplicar(encomenda.getCodigo(), pedido.id()));
        assertEquals(new BigDecimal("100.00"), encomenda.precoTotal());
    }

    private Encomenda novaEncomenda() {
        Cliente cliente = clientes.save(new Cliente("Ana", "ana@example.com"));
        LocalDate hoje = LocalDate.now(ZoneId.of("America/Fortaleza"));
        Encomenda nova = new Encomenda("ENC-" + UUID.randomUUID(), cliente, autor, CanalOrigem.WHATSAPP, hoje,
                Instant.now(), new ItemEncomenda("Caixa", 1, "Nome em dourado", List.of()));
        nova.aprovar(new BigDecimal("100"), BigDecimal.ZERO, hoje.plusDays(10), hoje.plusDays(5), autor, Instant.now());
        return encomendas.saveAndFlush(nova);
    }
}

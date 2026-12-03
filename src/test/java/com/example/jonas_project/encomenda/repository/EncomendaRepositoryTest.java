package com.example.jonas_project.encomenda.repository;

import com.example.jonas_project.cliente.entity.Cliente;
import com.example.jonas_project.cliente.repository.ClienteRepository;
import com.example.jonas_project.encomenda.entity.Encomenda;
import com.example.jonas_project.encomenda.entity.HistoricoEncomenda;
import com.example.jonas_project.encomenda.entity.ItemEncomenda;
import com.example.jonas_project.encomenda.enums.CanalOrigem;
import com.example.jonas_project.encomenda.enums.TipoEventoEncomenda;
import com.example.jonas_project.usuario.entity.PerfilUsuario;
import com.example.jonas_project.usuario.entity.Usuario;
import com.example.jonas_project.usuario.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Roda contra o PostgreSQL configurado; o @Transactional desfaz as inserções. */
@SpringBootTest
@Transactional
class EncomendaRepositoryTest {
    @Autowired
    EncomendaRepository encomendas;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ClienteRepository clientes;

    @Autowired
    EntityManager banco;

    @Test
    void encomendaPendenteVoltaDoBancoSemPlanejamento() {
        Usuario autor = usuarios.save(new Usuario("Rita", UUID.randomUUID() + "@example.com", "{noop}x",
                PerfilUsuario.FUNCIONARIO));
        String codigo = "ENC-" + UUID.randomUUID();
        encomendas.saveAndFlush(new Encomenda(codigo, clientes.save(new Cliente("Ana", "ana@example.com")), autor,
                CanalOrigem.WHATSAPP, LocalDate.now(ZoneId.of("America/Fortaleza")).plusDays(1), Instant.now(),
                new ItemEncomenda("Caixa", 1, "Nome em dourado", List.of())));
        banco.clear();

        // com as colunas do planejamento nulas o @Embedded volta nulo, e os getters não podem quebrar
        Encomenda pendente = encomendas.findByCodigo(codigo).orElseThrow();
        assertNull(pendente.getPrecoBruto());
        assertNull(pendente.precoTotal());
        assertNull(pendente.getInicioPlanejadoEm());
    }

    @Test
    void historicoGravaELeAntesEDepoisComoJson() {
        Usuario autor = usuarios.save(new Usuario("Rita", UUID.randomUUID() + "@example.com", "{noop}x",
                PerfilUsuario.FUNCIONARIO));
        Cliente cliente = clientes.save(new Cliente("Ana", "ana@example.com"));
        LocalDate amanha = LocalDate.now(ZoneId.of("America/Fortaleza")).plusDays(1);
        String codigo = "ENC-" + UUID.randomUUID();
        Encomenda encomenda = new Encomenda(codigo, cliente, autor, CanalOrigem.WHATSAPP, amanha, Instant.now(),
                new ItemEncomenda("Caixa", 1, "Nome em dourado", List.of()));
        encomenda.aprovar(new BigDecimal("100"), BigDecimal.ZERO, amanha.plusDays(2), amanha.plusDays(1),
                autor, Instant.now());
        encomendas.saveAndFlush(encomenda);
        banco.clear();

        List<HistoricoEncomenda> eventos = encomendas.findByCodigo(codigo).orElseThrow().getHistorico();
        assertEquals(List.of(TipoEventoEncomenda.CADASTRADA, TipoEventoEncomenda.STATUS_ALTERADO),
                eventos.stream().map(HistoricoEncomenda::getOperacao).toList());
        assertNull(eventos.getFirst().getDadosAnteriores());
        assertEquals(Map.of("status", "PENDENTE"), eventos.get(1).getDadosAnteriores());
        assertEquals(Map.of("status", "APROVADA"), eventos.get(1).getDadosNovos());

        // a coluna é jsonb: o painel pode filtrar pelo status novo direto no banco
        Number aprovadas = (Number) banco.createNativeQuery("""
                        select count(*) from historicos_encomenda
                        where encomenda_id = :id and dados_novos ->> 'status' = 'APROVADA'""")
                .setParameter("id", encomenda.getId()).getSingleResult();
        assertEquals(1, aprovadas.intValue());
    }
}

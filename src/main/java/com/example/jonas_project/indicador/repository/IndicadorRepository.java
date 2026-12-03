package com.example.jonas_project.indicador.repository;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Agregações do painel; o período é [inicio, fim), em instantes já convertidos do fuso da loja. */
@Repository
public class IndicadorRepository {
    private final EntityManager banco;

    public IndicadorRepository(EntityManager banco) {
        this.banco = banco;
    }

    public long contarCadastradas(Instant inicio, Instant fim) {
        return banco.createQuery("""
                        select count(e) from Encomenda e
                        where e.cadastradaEm >= :inicio and e.cadastradaEm < :fim""", Long.class)
                .setParameter("inicio", inicio).setParameter("fim", fim).getSingleResult();
    }

    /**
     * [status novo, quantidade] das mudanças de status registradas no histórico.
     * Cancelamentos gravados antes da auditoria têm o status em {"texto": ...}, como a V10 os converteu.
     */
    public List<Object[]> contarMudancasDeStatus(Instant inicio, Instant fim) {
        return lista(banco.createNativeQuery("""
                        select coalesce(dados_novos ->> 'status', dados_novos ->> 'texto'), count(*)
                        from historicos_encomenda
                        where operacao in ('STATUS_ALTERADO', 'ENTREGUE', 'CANCELADA')
                          and ocorrida_em >= :inicio and ocorrida_em < :fim
                        group by 1""")
                .setParameter("inicio", inicio).setParameter("fim", fim).getResultList());
    }

    /** [status, quantidade] de todas as encomendas agora, sem filtro de período. */
    public List<Object[]> contarPorStatusAtual() {
        return banco.createQuery("select e.status, count(e) from Encomenda e group by e.status", Object[].class)
                .getResultList();
    }

    /** [canal, quantidade] das encomendas cadastradas no período, do mais usado ao menos usado. */
    public List<Object[]> contarCanais(Instant inicio, Instant fim) {
        return banco.createQuery("""
                        select e.canalOrigem, count(e) from Encomenda e
                        where e.cadastradaEm >= :inicio and e.cadastradaEm < :fim
                        group by e.canalOrigem order by count(e) desc, e.canalOrigem""", Object[].class)
                .setParameter("inicio", inicio).setParameter("fim", fim).getResultList();
    }

    /**
     * [soma do preço final, quantidade] das encomendas aprovadas no período e não canceladas depois.
     * Usa o evento de aprovação, porque aprovada_em é regravado quando uma alteração é aplicada.
     */
    public Object[] somarVendido(Instant inicio, Instant fim) {
        return (Object[]) banco.createNativeQuery("""
                        select coalesce(sum(e.preco_bruto - e.desconto), 0), count(*)
                        from historicos_encomenda h join encomendas e on e.id = h.encomenda_id
                        where h.operacao = 'STATUS_ALTERADO' and h.dados_novos ->> 'status' = 'APROVADA'
                          and h.ocorrida_em >= :inicio and h.ocorrida_em < :fim
                          and e.status <> 'CANCELADA'""")
                .setParameter("inicio", inicio).setParameter("fim", fim).getSingleResult();
    }

    public BigDecimal somarRecebido(Instant inicio, Instant fim) {
        return banco.createQuery("""
                        select coalesce(sum(p.valor), 0) from Pagamento p
                        where p.recebidoEm >= :inicio and p.recebidoEm < :fim and p.estornadoEm is null""",
                        BigDecimal.class)
                .setParameter("inicio", inicio).setParameter("fim", fim).getSingleResult();
    }

    @SuppressWarnings("unchecked")
    private static List<Object[]> lista(List<?> linhas) {
        return (List<Object[]>) linhas;
    }
}

-- Preserva o esforço já informado em pedidos antigos, fora do novo fluxo de aprovação.
alter table encomendas rename column esforco_horas to esforco_horas_legado;

alter table encomendas
    alter column limite_alteracao type date
    using (limite_alteracao at time zone 'America/Fortaleza')::date;

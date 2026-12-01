alter table encomendas
    alter column inicio_planejado_em type date
    using (inicio_planejado_em at time zone 'America/Fortaleza')::date;

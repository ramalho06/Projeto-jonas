-- O campo guarda quem cadastrou a encomenda, no mesmo padrão de aprovada_por_id e ciencia_por_id.
alter table encomendas rename column responsavel_id to cadastrada_por_id;
alter table encomendas rename constraint encomendas_responsavel_id_fkey to encomendas_cadastrada_por_id_fkey;

-- Antes e depois de cada evento passam a ser JSON só com os campos alterados.
-- Textos antigos (ex.: o status gravado pelo cancelamento) viram {"texto": "..."}: a entidade lê um objeto JSON.
alter table historicos_encomenda
    alter column dados_anteriores type jsonb
        using case when dados_anteriores is null then null else jsonb_build_object('texto', dados_anteriores) end,
    alter column dados_novos type jsonb
        using case when dados_novos is null then null else jsonb_build_object('texto', dados_novos) end;

# Auditoria de encomendas

A branch `feature/auditoria-encomendas` faz o histórico registrar todas as mudanças de status da encomenda e reorganiza a entidade `Encomenda`. Antes dela, só o cancelamento gravava evento: cadastro, aprovação, produção, pronta e entrega não deixavam rastro, e "em produção" e "pronta" nem tinham data. O trabalho parte da `main` após o merge `6604012` do PR #6 e prepara o painel da aba **Início**, que vai contar esses eventos por dia.

## Quem cadastrou a encomenda

A coluna `encomendas.responsavel_id` passou a se chamar `cadastrada_por_id` (migração V9), junto com a chave estrangeira. O campo sempre guardou quem cadastrou o pedido, preenchido com o usuário logado no `POST /encomendas` e nunca alterado depois. O nome "responsável" sugeria alguém que responde pelo pedido até o fim. O novo nome segue o padrão de `aprovada_por_id` e `ciencia_por_id`.

As colunas `responsavel_id` de pagamentos, custos e impedimentos não mudaram, porque nessas tabelas o termo descreve o que elas guardam.

## Eventos gravados

Cada ação grava um evento em `historicos_encomenda`, com o autor em `autor_id` e o instante em `ocorrida_em`.

| Ação | `operacao` | `dados_anteriores` | `dados_novos` | Visível ao cliente |
| --- | --- | --- | --- | --- |
| Cadastrar | `CADASTRADA` | vazio | `{"status": "PENDENTE"}` | sim |
| Aprovar | `STATUS_ALTERADO` | `{"status": "PENDENTE"}` | `{"status": "APROVADA"}` | sim |
| Reprovar | `STATUS_ALTERADO` | `{"status": "PENDENTE"}` | `{"status": "REPROVADA"}` | sim |
| Iniciar produção | `STATUS_ALTERADO` | `{"status": "APROVADA"}` | `{"status": "EM_PRODUCAO"}` | sim |
| Marcar pronta | `STATUS_ALTERADO` | `{"status": "EM_PRODUCAO"}` | `{"status": "PRONTA"}` | sim |
| Entregar | `ENTREGUE` | `{"status": "PRONTA"}` | `{"status": "ENTREGUE"}` | sim |
| Cancelar | `CANCELADA` | status anterior | `{"status": "CANCELADA"}` | sim |
| Aplicar alteração | `ALTERACAO_APROVADA` | campos alterados, antes | campos alterados, depois | não |
| Rejeitar ou expirar solicitação | `ALTERACAO_REJEITADA`, `ALTERACAO_EXPIRADA` | solicitação e status anterior | solicitação e status novo | não |

Iniciar produção e marcar pronta passaram a receber o usuário logado, para que o evento tenha autor.

Pagamento, ciência e impedimentos ainda não gravam evento, porque não mudam o status. Eles podem entrar depois no mesmo formato.

## Formato do JSON

As colunas `dados_anteriores` e `dados_novos` passaram de `text` para `jsonb` (migração V10). Na entidade `HistoricoEncomenda`, elas são `Map<String, Object>` mapeados com `@JdbcTypeCode(SqlTypes.JSON)`.

- O JSON guarda só os campos que mudaram. O id da encomenda fica de fora, porque cada linha já tem `encomenda_id`.
- Nas mudanças de status, o JSON guarda apenas o status. Preço, datas e modalidade continuam na própria encomenda e não são sobrescritos.
- A alteração aprovada guarda os campos da especificação que mudaram e o número do item alterado, por exemplo `{"precoTotal": "100.00", "quantidade": 10}` → `{"precoTotal": "120.00", "quantidade": 12}`. Valores em dinheiro e datas são gravados como texto, para não perder precisão.
- Como a coluna é `jsonb`, o banco consegue filtrar o conteúdo. O painel pode contar, por exemplo, quantas encomendas entraram em produção no dia com `dados_novos ->> 'status' = 'EM_PRODUCAO'` e `ocorrida_em` dentro do dia.

Antes desta branch, o cancelamento gravava o status em texto puro. A V10 converte esses textos em `{"texto": "..."}`, porque a entidade espera um objeto JSON.

## Visibilidade ao cliente

São duas regras diferentes:

1. **Quais encomendas cada perfil vê.** O cliente vê só as próprias encomendas, e funcionários e administradores veem todas. Essa regra pertence ao portal do cliente, que ainda não existe. Hoje um `CLIENTE` recebe `403` em todas as rotas de encomenda.
2. **Quais eventos do histórico o cliente vê, dentro das próprias encomendas.** É o que a coluna `visivel_ao_cliente` controla. Funcionários e administradores veem todos os eventos.

As mudanças de status são visíveis ao cliente, mas sem a justificativa. O motivo da reprovação e o do cancelamento costumam ser notas internas, então ficam só em `motivo_reprovacao` e `motivo_cancelamento`, na própria encomenda. As alterações e as solicitações rejeitadas ou expiradas não são visíveis ao cliente.

Nenhuma rota devolve o histórico ainda. A coluna já fica pronta para a ficha e para o portal.

## Organização da entidade `Encomenda`

A classe passou de 600 para 424 linhas. O critério foi:

- **Fica na entidade** toda regra que pode ser verificada só com os dados da própria encomenda e dos seus filhos (itens, solicitações, impedimentos). Essas regras são as invariantes. Se a entidade não as protegesse, um service novo poderia gravar um estado inválido só por esquecer uma checagem.
- **Sai da entidade** o que precisa de outra coisa, como banco, pagamentos ou usuário logado, ou o que não é regra da encomenda, como a formatação da auditoria.

| Mudança | Antes | Agora |
| --- | --- | --- |
| Montagem do JSON da auditoria | métodos privados da `Encomenda` | fábricas em `HistoricoEncomenda` (`mudancaDeStatus`, `alteracaoAplicada`, `mudancaDeSolicitacao`, `fotografiaDaEspecificacao`) |
| Preço, desconto, prazo, início e limite de alteração | cinco campos e a validação na `Encomenda` | `Planejamento`, um `@Embeddable` com a validação da aprovação. As colunas não mudaram e não houve migração. Fica nulo enquanto a encomenda está pendente. |
| Fuso de Fortaleza e a regra "hoje ou futuro" | métodos privados da `Encomenda` | `CalendarioOperacao`, usado pela encomenda e pelo planejamento |
| "Só cancela depois de aprovada" | `EncomendaService` | `Encomenda.cancelar` |
| "Só entrega se estiver pronta e quitada" | parte no `EncomendaService`, parte na entidade | `Encomenda.registrarEntrega`, que recebe o total pago e calcula o saldo. `PagamentoService.totalPago` fornece esse total. |
| Getters | 34 métodos escritos à mão | `@Getter` do Lombok na `Encomenda` e no `Planejamento` |

`aplicarAlteracao` continua na entidade de propósito. A operação muda a especificação, marca a solicitação como aplicada e zera a ciência e a conferência de materiais de uma só vez. Para tirá-la daí, `marcarAplicada()` e `ItemEncomenda.aplicarAlteracao()` teriam de virar públicos, e qualquer código poderia marcar uma solicitação como aplicada sem aplicá-la.

Com o Lombok, os getters que fazem mais do que devolver o campo continuam escritos à mão: os de lista devolvem uma cópia, e os de preço e datas tratam a encomenda ainda sem planejamento. `planejamento` e `revisao` não têm getter público. Um campo novo da `Encomenda` ganha getter automaticamente, então um campo que não deve sair da entidade precisa de `@Getter(AccessLevel.NONE)`. Na IDE, o Lombok exige o plugin e o processamento de anotações ligado. O Maven já está configurado.

As mensagens e os códigos HTTP dos fluxos de cancelar e entregar não mudaram.

## Verificação

- A suíte tem **46 testes**, todos passando. Entre eles:
  - a sequência completa de eventos do cadastro à entrega;
  - os eventos de reprovação e cancelamento, sem justificativa e com o motivo gravado na encomenda;
  - a alteração aprovada gravando só os campos alterados;
  - as duas invariantes que saíram do service.
- O `EncomendaRepositoryTest` roda no PostgreSQL configurado na aplicação e desfaz as inserções ao terminar. Ele cobre:
  - a ida e a volta do JSON;
  - a consulta `dados_novos ->> 'status'`;
  - uma encomenda pendente recarregada do banco, com o planejamento nulo.
- A conversão da V10 foi testada com linhas de texto numa transação desfeita. O banco local não tinha histórico antigo.
- Cada etapa passou por revisão com `/ponytail:ponytail-review` em um segundo terminal. Uma comparação das classes compiladas confirmou que os getters públicos da `Encomenda` são os mesmos de antes, com exceção do `getCadastradaPor()` da V9.

## Fora do escopo

- Uma rota que devolva o histórico, para a ficha ou para o portal.
- Eventos de pagamento, ciência e impedimento.
- Evento `CADASTRADA` retroativo para encomendas criadas antes desta branch. O painel pode contar os cadastros pela coluna `cadastrada_em`.
- O Lombok nas outras entidades.

[Ver o modelo de domínio](uml-dominio.md) · [Ver a gestão de funcionários](gestao-funcionarios.md)

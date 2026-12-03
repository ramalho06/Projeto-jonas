# Painel da aba Início

A branch `feature/painel-inicio` transforma a aba **Início** num painel com os números da operação num período, e leva o cadastro de encomenda para a aba **Encomendas**. Ela parte da `feature/materiais` (`07c731f`), que já inclui a auditoria de encomendas. O painel depende dessa auditoria, porque conta as mudanças de status pelo histórico.

## Rota

`GET /indicadores?inicio=AAAA-MM-DD&fim=AAAA-MM-DD`

- Exige o perfil `FUNCIONARIO` pelo `@CheckProfile(FUNCIONARIO)`, então funcionários e administradores acessam. Um `CLIENTE` recebe `403`.
- As duas datas entram no período e são interpretadas no fuso de Fortaleza. Uma encomenda das 23h30 de Fortaleza conta naquele dia, mesmo já sendo o dia seguinte em UTC.
- Sem datas, o período é dos últimos 30 dias, de hoje − 29 até hoje. Com só uma das datas, a outra segue o mesmo padrão.
- Uma data inicial posterior à final retorna `400`.
- A resposta devolve o período usado em `inicio` e `fim`.

| Campo | O que traz | Origem |
| --- | --- | --- |
| `cadastradas` | Encomendas cadastradas no período | coluna `encomendas.cadastrada_em` |
| `mudancasDeStatus` | Quantas encomendas foram aprovadas, entraram em produção, ficaram prontas, foram entregues, canceladas ou reprovadas no período | eventos do histórico, pelo status novo em `dados_novos` |
| `situacaoAtual` | Quantas encomendas estão em cada status agora, sem filtro de período | coluna `encomendas.status` |
| `canais` | Encomendas cadastradas no período por canal de origem, da mais usada à menos usada | coluna `encomendas.canal_origem` |
| `valores` | Vendido, recebido e valor médio por pedido. Vem só para o `ADMINISTRADOR`. | ver abaixo |

## Valores em dinheiro

| Valor | Definição |
| --- | --- |
| Vendido | Soma do preço final (`preco_bruto - desconto`) das encomendas aprovadas no período que não foram canceladas depois |
| Recebido | Soma dos pagamentos registrados no período que não foram estornados |
| Valor médio por pedido | Vendido dividido pelo número de encomendas que entraram no vendido. Fica nulo quando não há nenhuma. |

- O vendido mostra quanto negócio foi fechado no período, e o recebido mostra quanto dinheiro entrou. Os dois só coincidem quando o cliente paga tudo no dia da aprovação.
- O dia da aprovação vem do evento de aprovação no histórico, e não da coluna `aprovada_em`, porque uma alteração aplicada regrava essa coluna.
- O vendido usa o preço atual da encomenda. Se uma alteração mudar o preço depois, o novo valor aparece no período da aprovação.
- O recebido inclui pagamentos de encomendas canceladas depois, se não tiverem sido estornados.
- **Só o administrador vê valores.** O controller lê o perfil no token, que o `ValidadorContaJwt` confere contra o banco a cada requisição. Para os outros perfis, o service nem executa as somas e devolve `valores` nulo. O valor fica fora da resposta, e não só escondido na tela.

## Contagem pelo histórico

As mudanças de status e o vendido vêm dos eventos gravados pela auditoria (`STATUS_ALTERADO`, `ENTREGUE` e `CANCELADA`). Por isso:

- **Movimentações anteriores à auditoria não aparecem.** Aprovações, produção e entregas feitas antes dela não têm evento. Isso foi aceito porque o projeto está em homologação e os períodos usados no painel já têm auditoria. Cadastradas e canais usam a coluna da encomenda e cobrem todas.
- **Cancelamentos antigos contam.** Antes da auditoria, o cancelamento já gravava evento, com o status em texto. A V10 converteu esses textos em `{"texto": "CANCELADA"}`, e a consulta lê esse formato além de `{"status": ...}`. Um valor desconhecido no histórico é ignorado e não derruba o painel.

As consultas ficam em `IndicadorRepository` e agregam no banco (`count` e `sum` com `group by`), sem carregar as encomendas para o Java. Elas não têm índices nas colunas de data, o que é suficiente para o volume atual.

## Painel

- O filtro **De / Até** fica no topo. Enquanto ninguém aplica um filtro, o painel deixa a API escolher os últimos 30 dias, que avançam com o calendário mesmo numa sessão aberta de um dia para o outro. Um período aplicado é mantido até a pessoa sair da conta.
- Os campos de data do filtro aceitam datas passadas. Eles têm `data-qualquer-data`, que os tira da regra do formulário que limita as datas a hoje ou depois.
- **Movimento no período** mostra cartões com as cadastradas e as mudanças de status.
- **Valores no período** aparece só quando a API manda valores, ou seja, só para o administrador.
- **Canais de origem** e **Situação atual** usam barras simples em CSS, sem biblioteca de gráficos. A barra é decorativa (`aria-hidden`), e o número fica escrito ao lado.
- O painel recarrega sempre que a pessoa volta para a aba **Início**, porque os números mudam com as ações das outras abas. Se a carga falhar, o painel abre do mesmo jeito e mostra o erro.

## Cadastro de encomenda

O formulário saiu da aba **Início** e virou o modal **Nova encomenda**, aberto por um botão no topo da aba **Encomendas**.

- Os campos e as regras são os mesmos de antes, inclusive a exigência de cliente e de material cadastrados.
- Os erros de validação aparecem dentro do modal.
- Ao salvar, o modal fecha e a ficha da encomenda abre como antes.
- Cancelar ou apertar Esc fecha o modal e limpa o formulário.

## Mudança fora do módulo

`CalendarioOperacao` passou a ser público e ganhou `inicioDoDia(LocalDate)`, para que o módulo de indicadores converta os dias de Fortaleza em instantes. Os períodos são semiabertos, de `[inicioDoDia(de), inicioDoDia(ate + 1))`.

## Verificação

- A suíte tem **50 testes**, todos passando.
- O `IndicadorServiceTest` roda no PostgreSQL configurado na aplicação e desfaz as inserções ao terminar. Os dados ficam em 2031, onde não há encomendas reais, para que as contagens sejam exatas. Ele cobre:
  - a virada de dia no fuso;
  - a encomenda cancelada fora do vendido;
  - o período padrão de 30 dias;
  - os valores nulos para quem não é administrador;
  - a data inicial posterior à final;
  - um cancelamento gravado no formato antigo.
- O `IndicadorControllerTest` cobre o `403` para `CLIENTE` e confere que a decisão de mostrar valores vem do perfil no token.
- A implementação passou por revisão com `/ponytail:ponytail-review` em um segundo terminal. As duas correções feitas depois da revisão, para cancelamentos antigos e para o período padrão que avança, entraram sem nova revisão.
- O painel ainda não foi verificado no navegador. Faltam conferir os cartões, as barras e o modal em telas largas e estreitas.

## Fora do escopo

- Índices nas colunas de data, se o histórico crescer muito.
- Limite máximo de tamanho do período.
- O valor a receber (preço final das encomendas em aberto menos o que já foi pago).
- Eventos de aprovação, produção e entrega para o período anterior à auditoria.

[Consultar as rotas](../README.md#rotas-para-testar-no-insomnia) · [Ver a auditoria de encomendas](auditoria-encomendas.md)

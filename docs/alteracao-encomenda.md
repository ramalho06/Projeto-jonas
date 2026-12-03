# Alteração de encomenda

A branch `feature/alteracao-encomenda` expõe o fluxo de pedidos de alteração, que já existia no domínio, pela API e pela ficha da aba **Encomendas**. Antes dela, as regras estavam em `SolicitacaoAlteracao` e `Encomenda`, mas nenhuma rota nem tela permitia usá-las. A branch parte da `main` (`ffd0a25`, merge do PR #11).

## Quem usa

Funcionários e administradores registram e conduzem o pedido que o cliente fez por WhatsApp, telefone, Instagram, presencialmente ou pelo canal **Portal**. O próprio cliente não acessa o fluxo, nem pela tela nem pela API. O perfil `CLIENTE` recebe `403`, porque o portal do cliente ainda não existe.

## Prazo para pedir alterações

- Só uma encomenda **aprovada** aceita pedidos de alteração.
- O pedido pode ser feito **até a véspera do início planejado**, no horário de Fortaleza. Na véspera, às 23h59, ainda é permitido. À meia-noite do dia do início, já não é.
- A mesma regra vale para todas as etapas seguintes: analisar, registrar a concordância e aplicar. Fora do prazo, o backend recusa qualquer uma delas com "O prazo para alterações terminou: elas vão até a véspera do início planejado.".

Essa regra substitui o antigo **limite de alteração**. A data saiu do `Planejamento`, do formulário e da rota de aprovação e da resposta da encomenda. A coluna `encomendas.limite_alteracao` continua no banco, sem uso, então não houve migração. Nas encomendas aprovadas antes desta mudança, o limite gravado deixa de valer e passa a contar a véspera do início planejado.

A aprovação aceita um início planejado igual ao dia de hoje. Nesse caso, a encomenda já nasce sem prazo para alterações.

## Etapas

```
registrar pedido ─► PENDENTE ──autorizar──► AUTORIZADA ──aplicar──► APLICADA
                        │            └─(muda preço ou prazo)─► AGUARDANDO_CONCORDANCIA
                        │                                          └─concordância─► AUTORIZADA
                        ├─rejeitar─► REJEITADA
                        ├─(prazo vencido ao iniciar a produção, ou especificação mudou)─► EXPIRADA
                        └─(encomenda cancelada)─► CANCELADA
```

- **Registrar.** O pedido traz o canal e só o que muda:
  - um novo preço total, já com o desconto;
  - um novo prazo prometido;
  - um item, com nova quantidade, nova personalização ou as duas.

  É preciso mudar pelo menos uma coisa. O novo prazo não pode estar no passado, e o item tem que ser desta encomenda.
- **Analisar.** Um funcionário autoriza ou rejeita o pedido, com justificativa obrigatória. Se ele muda o preço ou o prazo, a autorização o deixa aguardando a concordância do cliente.
- **Concordância.** O funcionário registra que o cliente concordou. O domínio grava só o horário. Ele não grava quem registrou nem por qual canal.
- **Aplicar.** A encomenda passa a valer com os novos dados:
  - o novo preço não pode ficar abaixo do total já pago;
  - o número de alterações aumenta em um;
  - a confirmação de leitura e a conferência de materiais são zeradas e precisam ser feitas de novo antes da produção.

Outras regras do domínio:

- **Pedido desatualizado.** Cada pedido guarda o número de alterações da encomenda no momento em que foi feito. Se outra alteração for aplicada antes, os pedidos abertos não podem mais ser autorizados, receber concordância nem ser aplicados.
- **Produção.** Um pedido aberto dentro do prazo impede iniciar a produção. Ao iniciar a produção, os pedidos que ficaram vencidos expiram.

As etapas não podem ser puladas pela API, porque cada uma exige o status certo do pedido. Todas as mudanças travam a encomenda no banco (`buscarParaAtualizar`), então duas ações simultâneas na mesma encomenda esperam uma pela outra.

## Rotas

Todas ficam em `/encomendas/{codigo}/alteracoes` e exigem o perfil `FUNCIONARIO` (o administrador também passa).

| Método | Rota | Operação |
| --- | --- | --- |
| GET | `/encomendas/{codigo}/alteracoes` | Lista os pedidos da encomenda, do mais recente ao mais antigo |
| POST | `/encomendas/{codigo}/alteracoes` | Registra um pedido. Recebe `canal`, `precoProposto`, `prazoProposto`, `itemId`, `quantidadeProposta` e `personalizacaoProposta`, todos opcionais menos o canal. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/autorizacao` | Autoriza o pedido. Recebe `justificativa`. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/rejeicao` | Rejeita o pedido. Recebe `justificativa`. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/concordancia` | Registra a concordância do cliente |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/aplicacao` | Aplica o pedido autorizado |

Dados inválidos retornam `400`, uma etapa fora de ordem ou fora do prazo retorna `409`, e um pedido ou uma encomenda inexistente retorna `404`.

O `AlteracaoEncomendaService` coordena as etapas e o `AlteracaoEncomendaController` as expõe. As regras continuam na `Encomenda` e na `SolicitacaoAlteracao`. Os pedidos não têm repository próprio: eles são lidos pela lista da encomenda e gravados em cascata com ela. Na criação, um `flush` gera o id que a resposta devolve.

## Ficha da encomenda

A seção **Alterações** aparece na ficha quando a encomenda está aprovada ou já tem algum pedido.

- Um texto informa até quando dá para pedir alterações, ou quando o prazo terminou.
- O formulário **Registrar pedido de alteração** aparece só dentro do prazo e pede para preencher só o que muda.
- Cada pedido mostra:
  - a data, o canal e quem registrou;
  - o status;
  - as mudanças propostas;
  - quem analisou e a justificativa, quando houver.
- Dentro do prazo, cada pedido mostra o botão da próxima etapa:
  - **Pendente:** campo de justificativa, **Autorizar** e **Rejeitar** (em vermelho);
  - **Aguardando concordância:** **Registrar concordância do cliente**;
  - **Autorizado:** **Aplicar alteração**.
- Cada etapa pede confirmação antes, com a confirmação compartilhada do painel. O texto explica o efeito da etapa.
- Depois de cada etapa, a ficha e a lista de encomendas recarregam.

## Histórico

O histórico da encomenda registra três eventos deste fluxo, nenhum deles visível ao cliente:

- **Alteração aplicada:** `ALTERACAO_APROVADA`, com os campos que mudaram;
- **Pedido rejeitado:** `ALTERACAO_REJEITADA`;
- **Pedido expirado:** `ALTERACAO_EXPIRADA`.

O registro do pedido, a autorização e a concordância não geram evento.

O painel da aba **Início** conta as aprovações pelo evento de aprovação. Por isso, uma alteração aplicada não faz a encomenda contar de novo como vendida no dia da alteração.

## Verificação

- A suíte tem **54 testes**, todos passando.
- O `AlteracaoEncomendaServiceTest` roda no PostgreSQL configurado na aplicação e desfaz as inserções ao terminar. Ele cobre:
  - o pedido de preço que passa pela concordância e atualiza a encomenda;
  - o pedido de item que dispensa a concordância;
  - o item de outra encomenda;
  - o novo preço abaixo do total já pago.
- O `AlteracaoEncomendaControllerTest` cobre o `403` para `CLIENTE`.
- Um teste da entidade cobre o último minuto da véspera e a meia-noite do dia do início planejado.
- A revisão foi feita no próprio terminal, porque o segundo terminal não estava disponível nesta sessão. Ela levou a uma correção: os botões das etapas só aparecem dentro do prazo, porque fora dele o backend recusa todas.
- A ficha ainda não foi verificada no navegador.

## Fora do escopo

- O pedido feito pelo próprio cliente, que depende do portal.
- Registrar quem confirmou a concordância e por qual canal.
- Uma rotina que expire os pedidos vencidos sem esperar o início da produção.
- Eventos de histórico para o registro, a autorização e a concordância.

[Consultar as rotas](../README.md#rotas-para-testar-no-insomnia) · [Ver a auditoria de encomendas](auditoria-encomendas.md) · [Ver o painel da aba Início](painel-inicio.md)

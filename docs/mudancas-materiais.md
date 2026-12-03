# Materiais e estoque

A aba **Estoque** permite cadastrar materiais, corrigir quantidades por meio de movimentações e consultar o extrato. Cada item de uma nova encomenda usa um material do catálogo. O sistema dá baixa no estoque ao iniciar a produção e registra o que ficou faltando quando a equipe confirma que deseja prosseguir.

## Cadastro e movimentações

- O material é cadastrado pelo nome e começa com saldo zero. A tela trabalha apenas com quantidades. Internamente, o cadastro usa `un` para preencher a unidade do modelo existente.
- O nome pode ser editado na ficha. A quantidade muda por **Entrada**, **Saída** ou **Perda**, informando quantidade positiva e motivo. O consumo da produção é lançado pelo próprio sistema.
- A lista mostra o nome e o saldo disponível, como **CANECA PADRAO · 50 disponíveis**. Clicar no mesmo material novamente fecha a ficha.
- A ficha mostra os saldos físico, reservado e disponível. O saldo disponível é o físico menos o reservado. Saídas e perdas respeitam esse limite.
- O extrato registra o tipo, a quantidade, a data, o autor e o motivo de cada movimentação, com as mais recentes primeiro. O aviso **Movimentação registrada.** some após três segundos.

## Encomenda, produção e pendências

1. Ao cadastrar uma encomenda, selecione um material ativo para cada item. Cada unidade do item precisa de uma unidade do material. Se o mesmo material estiver em vários itens, as quantidades são somadas na hora da baixa.
2. O cadastro e a aprovação mantêm o saldo. Após confirmar o preparo, **Iniciar produção** tenta baixar os materiais. Se faltar saldo, a primeira tentativa retorna `409` com o código `ESTOQUE_INSUFICIENTE`. A transação desfaz as baixas iniciadas e a encomenda permanece no estado anterior.
3. A interface oferece a opção de prosseguir mesmo com falta. Por exemplo, se a encomenda precisar de três canecas e houver duas disponíveis, o sistema baixa duas, deixa o saldo disponível em zero e registra uma caneca pendente.
4. Quando o material chegar, registre uma entrada e use **Dar baixa** em **Itens pendentes**. A baixa usa o menor valor entre o saldo e a quantidade faltante. Se ainda faltar material, a pendência permanece na lista. Ao cobrir tudo, ela sai da lista. Com saldo zero, a API recusa a baixa.

Ao cancelar uma encomenda **em produção**, o sistema devolve o que já foi baixado, incluindo baixas posteriores feitas pela lista de pendências. A devolução aparece no extrato como entrada. Ao cancelar uma encomenda **pronta**, o consumo é mantido. O cancelamento encerra as pendências restantes nos dois casos.

Encomendas antigas que já estavam no banco continuam com os dados que tinham. A baixa considera os vínculos com materiais registrados nos itens, sem deduzir material pelo nome do produto.

## Exclusão e arquivamento

| Situação ao confirmar **Excluir material** | Resultado |
| --- | --- |
| Tem saldo físico, pendência aberta ou vínculo com uma encomenda pendente, aprovada, em produção ou pronta | A API retorna `409` e a tela informa o motivo. |
| Saldo zerado, sem bloqueios e sem histórico | O cadastro é removido do banco. |
| Saldo zerado, sem bloqueios e com histórico de vínculo, movimentação, reserva ou consumo | O cadastro é marcado como arquivado para preservar as referências e o extrato. |

Materiais arquivados saem da lista de estoque e da seleção de itens para novas encomendas. A tela exibe apenas materiais ativos. O registro arquivado permanece no banco e o extrato continua disponível pela API quando se conhece o ID.

## Endpoints

As rotas abaixo exigem autenticação e usam `@CheckProfile(FUNCIONARIO)`. O administrador também pode acessá-las pela regra de autorização existente no projeto.

| Método e rota | Uso |
| --- | --- |
| `GET /materiais` | Lista materiais ativos e seus saldos. |
| `POST /materiais` | Cadastra o material com `nome`. |
| `PATCH /materiais/{id}` | Atualiza o `nome` do material. |
| `DELETE /materiais/{id}` | Exclui ou arquiva o material. Retorna `204` em caso de sucesso. |
| `GET /materiais/{id}/movimentacoes` | Consulta o extrato do material. |
| `POST /materiais/{id}/movimentacoes` | Registra `tipo`, `quantidade` e `motivo`. |
| `GET /materiais/pendencias` | Lista pendências de materiais em aberto. |
| `POST /materiais/pendencias/{id}/baixas` | Usa o saldo disponível para cobrir a pendência. A requisição dispensa corpo. |
| `POST /encomendas` | Passa a exigir `materialId` em cada item. |
| `PATCH /encomendas/{codigo}/producao` | Inicia a produção e baixa o estoque. Aceita `?confirmarFalta=true`. |
| `PATCH /encomendas/{codigo}/cancelamento` | Cancela a encomenda e aplica a regra de devolução correspondente ao status. |

## Organização do código e do banco

- `MaterialService` concentra o cadastro, a busca para vincular itens, a edição e a decisão de excluir ou arquivar. `MovimentacaoEstoqueService` processa os lançamentos manuais e consulta o extrato.
- `EncomendaService` coordena a mudança de status e chama `EstoqueEncomendaService` para baixar ou devolver materiais na mesma transação. `PendenciaMaterialService` lista pendências e coordena a baixa solicitada pela equipe.
- Os repositórios bloqueiam os registros durante alterações concorrentes de saldo. Na produção e no cancelamento, os materiais são processados na ordem dos IDs. A baixa de uma pendência e o cancelamento usam o bloqueio da mesma encomenda para evitar atualizações simultâneas.
- A migration `V11` cria `consumos_material_encomenda`, que registra a quantidade necessária, a baixada e o encerramento por encomenda e material. A `V12` adiciona a coluna `arquivado` em `materiais` e mantém os registros existentes ativos.

## Como testar pela tela

1. Entre como funcionário ou administrador, cadastre `CANECA PADRAO` e registre uma entrada de duas unidades.
2. Cadastre uma encomenda de três canecas. Aprove, confirme o preparo e tente iniciar a produção. Feche a confirmação e confira se as duas unidades continuam disponíveis.
3. Tente novamente e confirme o início com falta de material. Confira o saldo disponível zero, o consumo de duas unidades no extrato e uma unidade em **Itens pendentes**.
4. Registre mais uma entrada e dê baixa na pendência. Ela deve sair da lista. Cancele enquanto a encomenda estiver em produção e confira a devolução das três unidades no extrato. Em outra encomenda, marque como pronta antes de cancelar e confira que o consumo foi mantido.
5. Tente excluir um material com saldo. Depois, compare dois materiais sem saldo e sem bloqueios, um recém-cadastrado e outro com movimentações antigas. O primeiro é excluído e o segundo é arquivado.

## Commits da implementação

| Commit | Mudança |
| --- | --- |
| `52c4457` | Cadastro, listagem e edição de nome de materiais. |
| `621932d` | Movimentações manuais e consulta ao extrato. |
| `ad89644` | Vínculo de um material de estoque por item de encomenda. |
| `92a4a83` | Baixa ao iniciar produção e devolução no cancelamento em produção. |
| `605b34a` | Consulta e baixa das pendências de material. |
| `427b1e3` | Aba Estoque e seção de itens pendentes. |
| `bb1e0b5` | Cadastro simplificado e exibição de quantidades. |
| `468c43e` | Saldo disponível na lista e fechamento da ficha ao clicar novamente. |
| `dae2e23` | Aviso de movimentação com duração de três segundos. |
| `b64fe3b` | Bloqueio de edição de materiais centralizado no repositório. |
| `266e9bc` | Atualização da ficha com a resposta do início de produção. |
| `07c731f` | Exclusão ou arquivamento com preservação de histórico. |

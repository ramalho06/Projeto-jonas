# Mudanças do MVP do Celebra

O MVP permite que a equipe acompanhe uma encomenda do cadastro à entrega. A entrega parte da `main` após o merge `f662310` do PR #4. Essa base já continha a autenticação por JWT, a autorização com `@CheckProfile` e o tratamento de erros de validação e de regras de negócio. Os 19 commits abaixo registram o que foi feito sobre essa base.

## Clientes e cadastro de encomendas

| Commit | Mudança |
| --- | --- |
| `381e621` | Adiciona cadastro de clientes por nome e contato e consulta por ID. Aplica `@CheckProfile(FUNCIONARIO)` ao controller inteiro, inclusive à listagem que já existia. Uma conta de login em `Usuario` e uma ficha comercial em `Cliente` são registros separados. |
| `efaeddc` | Adiciona cadastro, listagem, consulta da ficha e aprovação de encomendas. O pedido nasce como `PENDENTE`, vinculado a um cliente e a pelo menos um item. O backend gera a referência `ENC-…`, que identifica o pedido na tela e nas rotas da API. |
| `3e7e6dc` | Abre a ficha e confirma o cadastro usando a resposta do próprio `POST /encomendas`. Uma falha em consultas posteriores deixa de fazer parecer que o pedido não foi gravado, reduzindo o risco de um novo cadastro por engano. |

## Aprovação e planejamento

| Commit | Mudança |
| --- | --- |
| `82728b8` | Retira as horas de trabalho da aprovação e transforma o limite de alteração em uma data. A migração V6 preserva as horas antigas em uma coluna de legado e converte o limite para o dia correspondente no calendário de Fortaleza. O limite vale até o fim desse dia enquanto a encomenda estiver aprovada. |
| `0364a4c` | Impede datas anteriores ao dia atual no cadastro e na aprovação. O formulário limita as datas selecionáveis e o backend devolve `400` quando recebe uma data passada. A regra também vale para o prazo informado em uma solicitação de alteração no domínio. |
| `74e1ea0` | Faz o início planejado aceitar só data no formulário, no JSON e na entidade. A migração V7 converte os horários antigos para o dia local de Fortaleza. |
| `e7d01b2` | Bloqueia a aprovação quando o início planejado fica depois do prazo prometido. A ordem válida é **limite de alteração ≤ início planejado ≤ prazo prometido**. |

Na aprovação, o preço total é o preço bruto menos o desconto. O desconto pode chegar ao valor total do orçamento.

## Produção, pagamentos e encerramento

| Commit | Mudança |
| --- | --- |
| `0efd1a7` | Adiciona a confirmação de leitura da ficha vigente e de conferência manual de materiais. Com o preparo confirmado e sem bloqueios de produção, o pedido pode passar de `APROVADA` para `EM_PRODUCAO` e depois para `PRONTA`. |
| `41ed2bf` | Registra recebimentos parciais ou integrais e calcula o saldo. A mesma `chaveOperacao` com os mesmos dados devolve o pagamento já registrado. O bloqueio da encomenda durante a transação evita que recebimentos simultâneos ultrapassem o saldo. A entrega ou retirada só é registrada quando o pedido está pronto e quitado. |
| `ce17ad4` | Valida a precisão de preços e valores recebidos antes de gravar. Valores incompatíveis com as casas decimais ou com o limite suportado pelo banco retornam erro de validação. |
| `6b8ad44` | Permite cancelar uma encomenda aprovada, em produção ou pronta, com motivo obrigatório. O pedido passa a `CANCELADA`, fica fora do saldo a receber e mantém os pagamentos para consulta. Eventuais devoluções são tratadas à parte. |

## Autenticação e configuração local

| Commit | Mudança |
| --- | --- |
| `7d59def` | Mantém o login após recarregar a página usando um cookie `HttpOnly` com validade de até uma hora. O botão **Sair** remove o cookie. A API exige proteção CSRF para as operações de escrita autenticadas por cookie. O Insomnia continua usando o JWT como Bearer Token. |
| `e603fd3` | Confere no banco, a cada requisição protegida, se a conta continua ativa e com o mesmo perfil do JWT. Um token antigo deixa de valer após desativação ou troca de perfil. |
| `604d43b` | Valida o formato do e-mail e o tamanho do nome e do e-mail no cadastro. Dados inválidos retornam `400`. A duplicidade de e-mail retorna `409`, inclusive quando duas tentativas concorrem pelo mesmo endereço. |
| `9e71b37` | Versiona a regra de `.gitignore` para o arquivo `.env`, usado para guardar configurações e credenciais locais. |

Funcionários e administradores operam o painel interno. O cadastro público cria contas com perfil `CLIENTE`, sem acesso às rotas internas de clientes, encomendas e pagamentos.

## Painel e documentação

| Commit | Mudança |
| --- | --- |
| `4970fa3` | Cria o painel de demonstração em HTML, CSS e JavaScript. O Spring Boot serve a página inicial e o painel chama a API do mesmo endereço. |
| `6eee527` | Documenta como executar o projeto, preparar uma conta interna no banco de demonstração, testar as rotas pelo Insomnia e seguir o roteiro do MVP. |
| `fd95873` | Permite fechar a ficha clicando de novo na encomenda selecionada no histórico. |
| `cf8bd11` | Organiza a navegação em **Início**, **Clientes** e **Encomendas**. O cadastro fica em **Início** e abre a ficha ao salvar. **Encomendas** reúne o histórico, com filtros por status e a opção **Em aberto** para pendentes, aprovadas, em produção e prontas. |

## Como o código foi organizado

Os controllers recebem as requisições e encaminham as operações aos services. Os services coordenam transações e carregam dados pelos repositories. As entidades protegem as transições de estado, e os mappers entregam os campos definidos pelos DTOs. O tratamento comum diferencia `400` para dados inválidos, `404` para registro inexistente e `409` para conflito de estado ou duplicidade. O Spring Security aplica `401` quando a autenticação é inválida ou ausente e `403` quando o perfil autenticado não tem permissão.

## Verificação e escopo

- As sete migrações do Flyway foram aplicadas em PostgreSQL temporário. Também foram verificadas conversões de datas em pedidos já gravados nas versões anteriores do esquema.
- A versão do MVP em `3e7e6dc` passou nos **31 testes automatizados**. Pela API e pelo Edge, também foram verificados o cadastro, a aprovação, a produção, o saldo, a entrega, o cancelamento e a sessão após recarregar a página.
- O recorte entregue é o fluxo interno. Portal do cliente, solicitações de alteração pela API, baixa automática de material, lançamento de custos e estornos seguem no [backlog](../BACKLOG.md).

[Executar e demonstrar o MVP](../README.md#demonstrar-o-mvp) · [Consultar as rotas](../README.md#rotas-para-testar-no-insomnia) · [Ver o modelo de domínio](uml-dominio.md)

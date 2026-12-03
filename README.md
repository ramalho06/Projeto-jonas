# Sistema de Gestão de Encomendas Personalizadas

Aplicação web para centralizar o gerenciamento de encomendas
personalizadas, integrando atendimento, produção, financeiro e
administração em um único ambiente.

O projeto tem como objetivo garantir que todos os envolvidos trabalhem
com informações atualizadas sobre cada pedido, reduzindo retrabalho,
falhas de comunicação, atrasos e problemas no acompanhamento de
pagamentos.

## Arquitetura

O projeto adota um **monólito modular em Spring Boot com modelagem orientada
ao domínio (DDD)**. O código é organizado por área do negócio em `auth`,
`usuario`, `cliente`, `encomenda`, `pagamento`, `material` e `custo`.
Os módulos expostos pela API usam pacotes como `controller`, `dto`,
`mapper`, `service` e `repository`. As entidades no pacote `entity`
concentram as regras e transições de estado do domínio.

Um único processo e um banco PostgreSQL simplificam a execução e a manutenção
para uma equipe pequena. Essa estrutura permite coordenar em uma transação
operações que precisam acontecer juntas, como aplicar uma alteração e registrar
seu histórico. A separação por área torna as regras mais fáceis de
localizar e testar.

O modelo expõe operações como `aprovar`, `aplicarAlteracao` e
`iniciarProducao`. Esses métodos validam as condições da operação antes de
alterar o estado das entidades. Consulte o [diagrama de classes](docs/uml-dominio.md)
para ver os atributos, os métodos e as multiplicidades.

## Dependências

O projeto utiliza **Java 21** e **Maven**. As dependências são gerenciadas pelo Maven no arquivo [`pom.xml`](pom.xml).

### Aplicação

- **Spring Boot Data JPA** (`spring-boot-starter-data-jpa`) — persistência e acesso a dados com JPA.
- **Spring Boot Flyway** (`spring-boot-starter-flyway`) — gerenciamento de migrações do banco de dados.
- **Spring Boot Security** (`spring-boot-starter-security`) — autenticação e segurança.
- **OAuth2 Resource Server** (`spring-boot-starter-security-oauth2-resource-server`) — validação dos tokens JWT.
- **Spring Boot Web MVC** (`spring-boot-starter-webmvc`) — criação da aplicação web e APIs HTTP.
- **Flyway Database PostgreSQL** (`flyway-database-postgresql`) — suporte do Flyway ao PostgreSQL.
- **PostgreSQL JDBC Driver** (`postgresql`) — conexão com o banco PostgreSQL (runtime).

### Desenvolvimento

- **Spring Boot DevTools** (`spring-boot-devtools`) — recursos de desenvolvimento e reinicialização automática (runtime, opcional).
- **Lombok** (`lombok`) — redução de código repetitivo, como getters e construtores (opcional).

### Testes

- `spring-boot-starter-data-jpa-test`
- `spring-boot-starter-flyway-test`
- `spring-boot-starter-security-test`
- `spring-boot-starter-webmvc-test`

As dependências de teste são utilizadas apenas durante a execução dos testes.

## Executar o projeto

Instale o JDK 21 e tenha uma instância PostgreSQL acessível. Crie um banco
vazio chamado `encomendas` e use um usuário com permissão para criar tabelas
nesse banco. O Flyway aplica as migrações e o Hibernate valida o
esquema na inicialização.

A migração V8 cria a extensão `unaccent`, usada na busca de funcionários sem
acento. Ela vem no pacote contrib do PostgreSQL, que já acompanha o Homebrew e
a imagem Docker oficial. Para criá-la, o usuário da aplicação precisa ser dono
do banco (PostgreSQL 13 ou mais novo). Se não for, peça a um administrador
para rodar `create extension unaccent;` no banco antes de iniciar a aplicação.

No Linux ou macOS:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/encomendas
export SPRING_DATASOURCE_USERNAME=postgres
export SPRING_DATASOURCE_PASSWORD='sua-senha-local'
export SPRING_JPA_HIBERNATE_DDL_AUTO=validate
export SPRING_MVC_PROBLEMDETAILS_ENABLED=true
export APP_JWT_SEGREDO="$(openssl rand -hex 32)"
./mvnw spring-boot:run
```

No PowerShell:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/encomendas'
$env:SPRING_DATASOURCE_USERNAME = 'postgres'
$env:SPRING_DATASOURCE_PASSWORD = 'sua-senha-local'
$env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
$env:SPRING_MVC_PROBLEMDETAILS_ENABLED = 'true'
$env:APP_JWT_SEGREDO = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
.\mvnw.cmd spring-boot:run
```

Com o banco configurado, rode `./mvnw test` ou `.\mvnw.cmd test` para executar a
suíte. Para executar somente os testes do domínio no PowerShell, use
`.\mvnw.cmd '-Dtest=EncomendaTest' test`.

## Demonstrar o MVP

O [documento de mudanças do MVP](docs/mudancas-mvp.md) descreve o fluxo, as regras de negócio e os 19 commits da entrega.

O [documento de gestão de funcionários](docs/gestao-funcionarios.md) descreve o cadastro, a busca, a edição e a desativação de funcionários pelo administrador.

O [documento de auditoria de encomendas](docs/auditoria-encomendas.md) descreve os eventos gravados no histórico, o formato em JSON e a organização da entidade `Encomenda`.

O [documento de materiais e estoque](docs/mudancas-materiais.md) explica o cadastro, as movimentações, a baixa na produção e o tratamento das pendências.
O [documento do painel da aba Início](docs/painel-inicio.md) descreve os indicadores do período, os valores visíveis só ao administrador e o novo modal de cadastro de encomenda.

O [documento de alteração de encomenda](docs/alteracao-encomenda.md) descreve o prazo para pedir alterações, as etapas do pedido, as rotas e a seção **Alterações** da ficha.

Abra [a tela local do Celebra](http://localhost:8080/) com o Spring Boot em
execução. O painel é servido pela própria aplicação e chama a API real.
O navegador mantém o login em um cookie por até uma hora, inclusive ao
recarregar a página. O botão **Sair** remove o cookie de autenticação.

Para preparar uma conta interna num **banco local de demonstração**, use
**Criar conta de cliente para testes** na tela de login. Em seguida, ajuste
o perfil dessa conta pelo pgAdmin, no mesmo banco configurado na aplicação.
Substitua o e-mail do exemplo pelo que usou no cadastro.

```sql
UPDATE usuarios
SET perfil = 'FUNCIONARIO'
WHERE email = 'demo@example.com' AND perfil = 'CLIENTE';
```

Entre com essa conta para executar o roteiro.

As datas informadas no cadastro e na aprovação da encomenda devem ser de hoje
ou futuras, conforme o calendário de Fortaleza.

1. Em **Clientes**, informe nome e contato e cadastre um cliente.
2. Em **Início**, selecione o cliente, informe o canal, a data solicitada e pelo menos um item. Ao salvar, a ficha abre na aba **Encomendas**, onde você pode consultar o histórico e filtrar por status.
3. Na ficha, aprove a encomenda preenchendo preço e datas. Enquanto ela estiver aprovada, a seção **Alterações** da ficha aceita pedidos de alteração até a véspera do início planejado, no horário de Fortaleza. Cada pedido é analisado (autorizado ou rejeitado com justificativa), recebe a concordância do cliente quando muda preço ou prazo e depois é aplicado.
4. Confirme a leitura da ficha e a conferência dos materiais. Inicie a produção e marque a encomenda como pronta.
5. Registre um ou mais recebimentos até quitar o saldo. Registre a entrega ou a retirada.

Para desistir de uma encomenda aprovada antes da entrega, abra **Cancelamento**
na ficha e informe o motivo. O cancelamento encerra a encomenda e mantém os
recebimentos registrados para consulta. Eventuais devoluções são tratadas à parte.

### Testar pelo Swagger

Com a aplicação em execução, abra o [Swagger UI](http://localhost:8080/swagger-ui.html). Ele lista todas as rotas, os campos de cada requisição e as respostas. A especificação OpenAPI fica em `/v3/api-docs`.

1. Em `POST /auth/login`, clique em **Try it out**, informe e-mail e senha e execute.
2. Copie o campo `token` da resposta.
3. Clique em **Authorize**, cole o token e confirme. As requisições seguintes saem com `Authorization: Bearer <token>`.

A página do Swagger é pública, mas as rotas que ela descreve continuam exigindo o token e o perfil adequado. O token vale por uma hora.

Use sempre o **Authorize**. Se você estiver logado no painel no mesmo navegador e não autorizar, as leituras usam a sessão do painel e as escritas respondem `403` (proteção CSRF do cookie). As rotas `/auth/sessao` são da tela web e não funcionam pelo Swagger; use `POST /auth/login`.

Fora de homologação, desligue a documentação com as variáveis de ambiente `SPRINGDOC_API_DOCS_ENABLED=false` e `SPRINGDOC_SWAGGER_UI_ENABLED=false`. As rotas do Swagger passam a responder `404`.

### Rotas para testar no Insomnia

Depois de fazer login, copie o campo `token` da resposta e use **Bearer Token**
na aba de autenticação das rotas internas. Use o código retornado no cadastro
da encomenda no lugar de `{codigo}`.

| Método | Rota | Operação |
| --- | --- | --- |
| POST | `/auth/cadastro` | Criar uma conta com perfil `CLIENTE` |
| POST | `/auth/login` | Receber o JWT |
| GET | `/auth/sessao` | Consultar o usuário logado e seu perfil |
| GET | `/indicadores?inicio=&fim=` | Indicadores do painel no período, com datas `AAAA-MM-DD` inclusivas. Sem datas, usa os últimos 30 dias. Os valores em dinheiro (`valores`) só vêm para `ADMINISTRADOR`. |
| POST | `/usuarios/funcionarios` | Criar uma conta com perfil `FUNCIONARIO`. Só `ADMINISTRADOR`. Recebe `nome`, `email` e `senha`. |
| PATCH | `/usuarios/funcionarios/{id}` | Alterar `nome` e `email` de um funcionário. Só `ADMINISTRADOR`. Segue as mesmas regras do cadastro, inclusive `409` para e-mail já usado. |
| PATCH | `/usuarios/funcionarios/{id}/situacao` | Ativar ou desativar um funcionário. Só `ADMINISTRADOR`. Recebe `ativo` (`true` ou `false`). A conta desativada perde o acesso na próxima requisição. |
| GET | `/usuarios/funcionarios?nome=&ativo=` | Listar funcionários. Só `ADMINISTRADOR`. Os dois filtros são opcionais: `nome` busca por trecho sem diferenciar maiúsculas e `ativo` aceita `true` ou `false`. |
| POST | `/clientes` | Cadastrar nome e contato |
| GET | `/clientes/listar` | Listar clientes |
| GET | `/clientes/{id}` | Consultar um cliente |
| POST | `/encomendas` | Cadastrar uma encomenda com itens |
| GET | `/encomendas` | Listar encomendas |
| GET | `/encomendas/{codigo}` | Consultar a ficha |
| PATCH | `/encomendas/{codigo}/aprovacao` | Aprovar preço e planejamento. Envie `prazoPrometido` e `inicioPlanejadoEm` no formato `AAAA-MM-DD`. |
| GET | `/encomendas/{codigo}/alteracoes` | Listar os pedidos de alteração da encomenda, do mais recente ao mais antigo |
| POST | `/encomendas/{codigo}/alteracoes` | Registrar um pedido de alteração. Recebe `canal` e o que muda: `precoProposto` (novo preço total), `prazoProposto`, ou `itemId` com `quantidadeProposta` e/ou `personalizacaoProposta`. Só com a encomenda aprovada e até a véspera do início planejado. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/autorizacao` | Autorizar o pedido. Recebe `justificativa`. Se mudar preço ou prazo, ele passa a aguardar a concordância do cliente. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/rejeicao` | Rejeitar o pedido. Recebe `justificativa`. |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/concordancia` | Registrar que o cliente concordou com o novo preço ou prazo |
| PATCH | `/encomendas/{codigo}/alteracoes/{id}/aplicacao` | Aplicar o pedido autorizado na encomenda. O novo preço não pode ficar abaixo do total já pago. |
| PATCH | `/encomendas/{codigo}/preparo` | Confirmar a revisão em `alteracoesConsultadas` e a conferência de materiais |
| PATCH | `/encomendas/{codigo}/producao` | Iniciar a produção |
| PATCH | `/encomendas/{codigo}/pronta` | Marcar como pronta |
| POST | `/encomendas/{codigo}/pagamentos` | Registrar valor, forma e `chaveOperacao` |
| GET | `/encomendas/{codigo}/pagamentos` | Consultar os pagamentos e o saldo |
| PATCH | `/encomendas/{codigo}/entrega` | Registrar a entrega com a modalidade `ENTREGA` ou `RETIRADA` |
| PATCH | `/encomendas/{codigo}/cancelamento` | Cancelar uma encomenda aprovada e ainda não entregue. Recebe `justificativa`. |

Nas rotas internas, a API responde com `401` quando o JWT está ausente ou
inválido e com `403` quando o perfil é `CLIENTE`. O cadastro e a listagem de
funcionários respondem `403` também para `FUNCIONARIO`. Ao repetir um lançamento
de pagamento, envie a mesma `chaveOperacao` com o mesmo valor e forma.

A tela usa `POST /auth/sessao` para entrar e `DELETE /auth/sessao` para
sair. Em operações de escrita com cookie, a tela envia o token de
proteção retornado por `GET /auth/csrf`. No Insomnia, continue usando
`POST /auth/login` e o cabeçalho Bearer Token.

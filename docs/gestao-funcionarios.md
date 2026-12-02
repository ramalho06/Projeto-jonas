# Gestão de funcionários

A branch `feature/funcionarios` permite que o administrador cadastre, consulte, edite, desative e reative funcionários pelo painel. Antes dela, as contas internas só podiam ser criadas trocando o perfil direto no banco. O trabalho parte da `main` após o merge `a2dc809` do PR #5.

## Commits

| Commit | Mudança |
| --- | --- |
| `7396fc0` | Ignora os arquivos `.DS_Store` do macOS. |
| `7b192be` | Adiciona a migração V8, que cria a extensão `unaccent` do PostgreSQL. Ela permite buscar nomes sem diferenciar acentos. |
| `fe4f08d` | Adiciona `GET /auth/sessao`, que devolve o usuário logado e o seu perfil. O painel usa essa rota para decidir se mostra a aba **Funcionários**. |
| `64028f5` | Extrai do cadastro público a validação de e-mail e a gravação que trata o e-mail duplicado. O comportamento não muda, e o cadastro de funcionários passa a usar as mesmas regras. |
| `e371cb9` | Adiciona a API de funcionários, restrita ao `ADMINISTRADOR`: cadastro, listagem com filtros, edição de nome e e-mail e mudança de situação. O `UsuarioResponse` passa a informar `ativo`. |
| `f160def` | Adiciona a aba **Funcionários** ao painel, com lista, filtros, menu de ações por linha, modais de cadastro e edição e a confirmação compartilhada. |
| `3f9b9cb` | Documenta as rotas novas no README e o requisito da extensão `unaccent`. |

## Rotas

Todas as rotas de `/usuarios` exigem o perfil `ADMINISTRADOR` pelo `@CheckProfile(ADMINISTRADOR)` na classe `UsuarioController`. Um `FUNCIONARIO` ou um `CLIENTE` recebem `403`, e uma requisição sem login recebe `401`.

| Método | Rota | Operação |
| --- | --- | --- |
| GET | `/auth/sessao` | Devolve o usuário logado. Vale para qualquer perfil autenticado. |
| POST | `/usuarios/funcionarios` | Cria uma conta com perfil `FUNCIONARIO`. Recebe `nome`, `email` e `senha`. |
| GET | `/usuarios/funcionarios?nome=&ativo=` | Lista os funcionários em ordem de nome. Os dois filtros são opcionais. |
| PATCH | `/usuarios/funcionarios/{id}` | Altera `nome` e `email`. |
| PATCH | `/usuarios/funcionarios/{id}/situacao` | Ativa ou desativa a conta. Recebe `ativo` com `true` ou `false`. |

## Regras

- O perfil da conta é fixado pela rota. O cadastro público `POST /auth/cadastro` continua criando apenas `CLIENTE`, e nenhuma rota permite criar um `ADMINISTRADOR`.
- O cadastro e a edição seguem as mesmas validações do cadastro público: senha de 8 a 72 bytes, nome e e-mail com até 255 caracteres e formato de e-mail válido. Um e-mail já usado por outra conta retorna `409`, inclusive quando duas gravações concorrem.
- A edição e a mudança de situação só alcançam contas `FUNCIONARIO`. Um id de administrador, de cliente ou inexistente retorna `404`. Assim, o administrador não altera a própria conta nem a de outro administrador por essas rotas.
- Uma conta desativada perde o acesso na requisição seguinte, porque o `ValidadorContaJwt` confere no banco, a cada requisição, se a conta continua ativa. As encomendas em que ela aparece como responsável não mudam.
- Trocar o e-mail não encerra a sessão do funcionário, porque o token identifica a conta pelo id. O próximo login usa o e-mail novo.
- A busca por nome procura um trecho do nome sem diferenciar maiúsculas nem acentos: "jose" encontra "José". Os caracteres `%` e `_` funcionam como curinga. Esse comportamento foi aceito porque nomes de funcionários não os usam.

## Busca no banco

A listagem usa uma `@Query` em JPQL no `UsuarioRepository.buscarPorPerfil`. Métodos derivados do Spring Data não ignoram um filtro nulo e exigiriam um método para cada combinação de filtros. O service troca um `nome` nulo por texto vazio, que traz todos os nomes, e `ativo` nulo desliga o filtro de situação.

A extensão `unaccent` é criada pela migração V8. Para criá-la, o usuário da aplicação precisa ser dono do banco, no PostgreSQL 13 ou mais recente. Se não for, um administrador do banco precisa rodar `create extension unaccent;` antes de iniciar a aplicação. O README descreve esse requisito.

## Painel

- A aba **Funcionários** aparece apenas para o `ADMINISTRADOR`. Esconder a aba é só conveniência: quem bloqueia os outros perfis é o `403` do servidor.
- A lista mostra nome, e-mail e situação. Os filtros por nome e por situação (**Todos**, **Ativos**, **Inativos**) consultam a API.
- **Novo funcionário** abre um modal de cadastro. Os erros de validação aparecem dentro do modal.
- Cada linha tem um menu **…** com **Editar**, que abre o modal de nome e e-mail, e **Desativar**, em vermelho. Para uma conta inativa, a segunda opção é **Reativar**. O menu fecha ao clicar fora, ao sair com Tab ou ao apertar Esc.
- Salvar uma edição, desativar e reativar pedem confirmação antes de enviar a mudança. Fechar a confirmação com **Cancelar** ou Esc não altera nada.
- Depois de uma mudança, a lista recarrega e o foco volta ao menu **…** da mesma pessoa. Se o filtro esconder a linha, o foco vai para a lista.
- Se a lista de funcionários falhar ao carregar, o painel abre do mesmo jeito e mostra o erro.

## Confirmação compartilhada

A confirmação foi feita para ser reaproveitada nas outras telas, como edição de cliente e ações de encomenda. Hoje ela é usada apenas em **Funcionários**.

- O `<dialog id="modal-confirmacao">` fica fora das abas, no fim do `index.html`, para abrir em qualquer aba.
- A função `confirmar(texto, rotulo, perigo)`, no início do `celebra.js`, mostra o aviso e devolve `true` apenas quando a pessoa confirma.
- Com `perigo = true`, o botão de confirmar fica vermelho. Esse modo é indicado para ações destrutivas, como desativar ou cancelar.
- O leitor de tela anuncia o título e a pergunta, e o foco inicial fica em **Cancelar**.

```js
if (!await confirmar('Cancelar a encomenda ENC-…?', 'Cancelar encomenda', true)) return;
```

Quando um modal está aberto, `comunicar()` escreve a mensagem dentro dele. Para usar esse comportamento em um modal novo, inclua um `<p class="mensagem" role="alert" hidden>` nele.

## Verificação

- Ao fim da branch, a suíte tinha **41 testes**, todos passando. Os testes cobrem:
  - o `403` dos perfis sem permissão em cada rota;
  - as validações e o `409` do cadastro e da edição;
  - o `404` para contas que não são de funcionário;
  - a busca por nome sem diferenciar maiúsculas e acentos, contra o PostgreSQL;
  - a resposta de `GET /auth/sessao`.
- O `UsuarioRepositoryTest` roda no PostgreSQL configurado na aplicação e desfaz as inserções ao terminar. A ordem esperada do teste não depende da collation do banco.
- Cada etapa passou por revisão com `/ponytail:ponytail-review` em um segundo terminal. As correções de foco, acessibilidade, textos e testes apontadas nas revisões estão incluídas nos commits. A última mudança do front, que moveu a confirmação para fora das abas, entrou sem nova revisão.
- O painel ainda não foi verificado no navegador. Faltam conferir a posição do menu **…** na última linha e no celular, o foco com teclado e a leitura pelo leitor de tela.

## Fora do escopo

- A troca de senha de um funcionário pelo administrador.
- As funções operacionais do funcionário: `ATENDIMENTO`, `PRODUCAO`, `FINANCEIRO` e `ENTREGA`. O campo existe em `Usuario`, mas a autorização ainda não o usa.
- A confirmação nas outras telas.
- A paginação da lista de funcionários, desnecessária para algumas dezenas de contas.

[Consultar as rotas](../README.md#rotas-para-testar-no-insomnia) · [Ver as mudanças do MVP](mudancas-mvp.md)

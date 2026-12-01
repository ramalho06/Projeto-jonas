const elemento = (id) => document.getElementById(id);
const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });
const dataLocal = new Intl.DateTimeFormat('pt-BR');
const calendarioOperacao = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'America/Fortaleza', year: 'numeric', month: '2-digit', day: '2-digit'
});
const statusEncomenda = {
    PENDENTE: 'Pendente', APROVADA: 'Aprovada', REPROVADA: 'Reprovada',
    EM_PRODUCAO: 'Em produção', PRONTA: 'Pronta', ENTREGUE: 'Entregue', CANCELADA: 'Cancelada'
};
const formas = { PIX: 'Pix', DINHEIRO: 'Dinheiro', CARTAO: 'Cartão', TRANSFERENCIA: 'Transferência', OUTRA: 'Outra' };

let fichaAtual;
let chavePagamento;
let requisicaoFicha = 0;
let encomendasCadastradas = [];

function comunicar(texto, erro = false) {
    const mensagem = elemento('mensagem');
    mensagem.textContent = texto;
    mensagem.classList.toggle('erro', erro);
    mensagem.hidden = !texto;
}

async function api(caminho, metodo = 'GET', corpo) {
    const headers = {};
    if (metodo !== 'GET' && caminho !== '/auth/cadastro') {
        const csrf = await api('/auth/csrf');
        headers[csrf.headerName] = csrf.token;
    }
    if (corpo !== undefined) headers['Content-Type'] = 'application/json';
    const resposta = await fetch(caminho, { method: metodo, headers, body: JSON.stringify(corpo) });
    const dados = resposta.status === 204 ? null : await resposta.json().catch(() => null);
    if (!resposta.ok) {
        const sessaoExpirada = resposta.status === 401 && !elemento('painel').hidden;
        if (sessaoExpirada) voltarAoLogin();
        const mensagem = sessaoExpirada ? 'Sua sessão expirou. Entre novamente.'
            : dados?.detail || dados?.message || 'Falha na operação (' + resposta.status + ').';
        const erro = new Error(mensagem);
        erro.status = resposta.status;
        throw erro;
    }
    return dados;
}

function aoEnviar(id, acao) {
    const formulario = elemento(id);
    formulario.addEventListener('submit', async (evento) => {
        evento.preventDefault();
        atualizarDatasMinimas();
        if (!formulario.reportValidity()) return;
        const botao = formulario.querySelector('[type="submit"]');
        if (botao.disabled) return;
        botao.disabled = true;
        formulario.setAttribute('aria-busy', 'true');
        comunicar('');
        try {
            await acao(Object.fromEntries(new FormData(formulario)), formulario);
        } catch (erro) {
            comunicar(erro.message, true);
        } finally {
            formulario.removeAttribute('aria-busy');
            botao.disabled = id === 'entrega' && !elemento('entrega-pendente').hidden
                || id === 'criar-encomenda' && formulario.elements.clienteId.options.length < 2;
        }
    });
}

function criarElemento(tag, texto, classe) {
    const novo = document.createElement(tag);
    if (texto) novo.textContent = texto;
    if (classe) novo.className = classe;
    return novo;
}

function ativarPagina(pagina) {
    for (const botao of document.querySelectorAll('[data-pagina]')) {
        const ativa = botao.dataset.pagina === pagina;
        botao.setAttribute('aria-pressed', String(ativa));
        elemento('pagina-' + botao.dataset.pagina).hidden = !ativa;
    }
}

function voltarAoLogin() {
    fecharFicha();
    encomendasCadastradas = [];
    elemento('filtro-status').value = '';
    elemento('painel').hidden = true;
    elemento('sair').hidden = true;
    elemento('acesso').hidden = false;
    for (const id of ['ficha-dados', 'ficha-itens', 'lista-encomendas', 'lista-clientes', 'pagamentos-lista']) {
        elemento(id).replaceChildren();
    }
    for (const id of ['login', 'criar-cliente', 'aprovar', 'preparo', 'registrar-pagamento', 'entrega', 'cancelamento']) {
        elemento(id).reset();
    }
    reiniciarEncomenda();
    ativarPagina('inicio');
    comunicar('');
    elemento('login').elements.email.focus();
}

function mostrarClientes(clientes) {
    const lista = elemento('lista-clientes');
    const seletor = elemento('criar-encomenda').elements.clienteId;
    const selecionado = seletor.value;
    lista.replaceChildren();
    seletor.replaceChildren(new Option('Selecione um cliente', ''));
    for (const cliente of clientes) {
        const linha = criarElemento('div', '', 'registro');
        linha.append(criarElemento('strong', cliente.nome), criarElemento('small', cliente.contato));
        lista.append(linha);
        seletor.add(new Option(cliente.nome, cliente.id));
    }
    if ([...seletor.options].some((opcao) => opcao.value === selecionado)) seletor.value = selecionado;
    if (!clientes.length) lista.append(criarElemento('p', 'Cadastre um cliente para abrir a primeira encomenda.'));
    elemento('salvar-encomenda').disabled = !clientes.length;
    elemento('encomenda-sem-cliente').hidden = clientes.length > 0;
}

function mostrarEncomendas(encomendas) {
    encomendasCadastradas = encomendas;
    renderizarEncomendas();
}

function renderizarEncomendas() {
    const filtro = elemento('filtro-status').value;
    const encomendas = encomendasCadastradas.filter(({ status }) => {
        if (filtro === 'EM_ABERTO') return ['PENDENTE', 'APROVADA', 'EM_PRODUCAO', 'PRONTA'].includes(status);
        return !filtro || status === filtro;
    });
    const aviso = elemento('encomendas-vazias');
    aviso.textContent = filtro ? 'Nenhuma encomenda com esse status.' : 'As encomendas cadastradas aparecerão aqui.';
    aviso.hidden = encomendas.length > 0;
    const lista = elemento('lista-encomendas');
    lista.replaceChildren();
    for (const encomenda of encomendas) {
        const botao = criarElemento('button', '', 'registro');
        botao.type = 'button';
        botao.dataset.codigo = encomenda.codigo;
        botao.setAttribute('aria-controls', 'ficha-conteudo');
        botao.setAttribute('aria-label', encomenda.cliente + ', ' + statusEncomenda[encomenda.status] + ', ' + encomenda.codigo);
        botao.append(criarElemento('strong', encomenda.cliente),
            criarElemento('small', statusEncomenda[encomenda.status] + ' · ' + formatarData(encomenda.dataSolicitada)));
        botao.addEventListener('click', async () => {
            comunicar('');
            if (fichaAtual?.codigo === encomenda.codigo) {
                fecharFicha();
                return;
            }
            try {
                await abrirFicha(encomenda.codigo, true);
            } catch (erro) {
                comunicar(erro.message, true);
            }
        });
        lista.append(botao);
    }
    destacarFicha();
}

function destacarFicha() {
    for (const botao of elemento('lista-encomendas').querySelectorAll('button')) {
        const aberta = String(botao.dataset.codigo === fichaAtual?.codigo);
        botao.setAttribute('aria-current', aberta);
        botao.setAttribute('aria-expanded', aberta);
    }
}

function fecharFicha() {
    fichaAtual = undefined;
    chavePagamento = undefined;
    requisicaoFicha++;
    elemento('ficha-vazia').hidden = false;
    elemento('ficha-conteudo').hidden = true;
    destacarFicha();
}

function adicionarItem() {
    const lista = elemento('itens-formulario');
    const item = elemento('modelo-item').content.firstElementChild.cloneNode(true);
    const remover = item.querySelector('.remover-item');
    remover.addEventListener('click', () => {
        item.remove();
        atualizarRemocoes();
    });
    lista.append(item);
    atualizarRemocoes();
    return item;
}

function atualizarRemocoes() {
    const botoes = elemento('itens-formulario').querySelectorAll('.remover-item');
    for (const botao of botoes) botao.hidden = botoes.length === 1;
}

function reiniciarEncomenda() {
    elemento('criar-encomenda').reset();
    elemento('itens-formulario').replaceChildren();
    adicionarItem();
}

function formatarData(data) {
    return data ? dataLocal.format(new Date(data + 'T12:00:00')) : '—';
}

function atualizarDatasMinimas() {
    const hoje = calendarioOperacao.format(new Date());
    for (const campo of document.querySelectorAll('input[type="date"]')) {
        campo.min = hoje;
    }
}

function mostrarDados(id, pares) {
    const lista = elemento(id);
    lista.replaceChildren();
    for (const [rotulo, valor] of pares) {
        const grupo = document.createElement('div');
        grupo.append(criarElemento('dt', rotulo), criarElemento('dd', valor));
        lista.append(grupo);
    }
}

async function abrirFicha(codigo, focarFicha = false) {
    const ordem = ++requisicaoFicha;
    const caminho = '/encomendas/' + encodeURIComponent(codigo);
    const [encomenda, pagamentos] = await Promise.all([api(caminho), api(caminho + '/pagamentos')]);
    if (ordem !== requisicaoFicha) return;
    apresentarFicha(encomenda, pagamentos, focarFicha);
}

function apresentarFicha(encomenda, pagamentos, focarFicha) {
    if (fichaAtual?.codigo !== encomenda.codigo) {
        for (const id of ['aprovar', 'preparo', 'registrar-pagamento', 'entrega', 'cancelamento']) elemento(id).reset();
        chavePagamento = undefined;
    }
    fichaAtual = encomenda;
    mostrarFicha(encomenda, pagamentos);
    destacarFicha();
    if (focarFicha) elemento('titulo-ficha').focus();
}

function mostrarFicha(encomenda, pagamentos) {
    elemento('ficha-vazia').hidden = true;
    elemento('ficha-conteudo').hidden = false;
    elemento('ficha-cliente').textContent = encomenda.cliente;
    elemento('ficha-status').textContent = statusEncomenda[encomenda.status];
    elemento('ficha-codigo').textContent = encomenda.codigo;
    const dados = [
        ['Data solicitada', formatarData(encomenda.dataSolicitada)],
        ['Prazo prometido', formatarData(encomenda.prazoPrometido)],
        ['Preço total', encomenda.precoTotal == null ? 'A definir' : moeda.format(encomenda.precoTotal)],
        ['Preparo', encomenda.cienciaEm && encomenda.materiaisConferidosEm ? 'Confirmado' : 'A confirmar']
    ];
    if (encomenda.inicioPlanejadoEm) dados.push(['Início planejado', formatarData(encomenda.inicioPlanejadoEm)]);
    if (encomenda.entregueEm) {
        dados.push(['Modalidade', encomenda.modalidadeEntrega === 'RETIRADA' ? 'Retirada' : 'Entrega'],
            ['Entrega registrada em', dataLocal.format(new Date(encomenda.entregueEm))]);
    }
    if (encomenda.motivoCancelamento) dados.push(['Motivo do cancelamento', encomenda.motivoCancelamento]);
    mostrarDados('ficha-dados', dados);
    elemento('ficha-itens').replaceChildren(...encomenda.itens.map((item) =>
        criarElemento('li', item.quantidade + ' × ' + item.tipoProduto + ' — ' + item.personalizacao)));

    const status = encomenda.status;
    const preparada = encomenda.cienciaEm && encomenda.materiaisConferidosEm;
    const emAndamento = ['APROVADA', 'EM_PRODUCAO', 'PRONTA'].includes(status);
    elemento('aprovar').hidden = status !== 'PENDENTE';
    elemento('preparo').hidden = status !== 'APROVADA' || preparada;
    elemento('producao').hidden = status !== 'APROVADA' || !preparada;
    elemento('pronta').hidden = status !== 'EM_PRODUCAO';
    elemento('financeiro').hidden = encomenda.precoTotal == null;
    elemento('registrar-pagamento').hidden = !emAndamento || pagamentos.saldoEmAberto <= 0;
    elemento('cancelamento').hidden = !emAndamento;
    elemento('entrega').hidden = status !== 'PRONTA';
    elemento('entrega-pendente').hidden = pagamentos.saldoEmAberto === 0;
    elemento('entrega').querySelector('button').disabled = pagamentos.saldoEmAberto !== 0;

    if (encomenda.precoTotal != null) {
        const totais = [['Total pago', moeda.format(pagamentos.totalPago)]];
        if (pagamentos.saldoEmAberto != null) totais.push(['Saldo em aberto', moeda.format(pagamentos.saldoEmAberto)]);
        mostrarDados('pagamentos-dados', totais);
        elemento('pagamentos-lista').replaceChildren(...pagamentos.pagamentos.map((pagamento) =>
            criarElemento('li', moeda.format(pagamento.valor) + ' · ' + formas[pagamento.forma]
                + (pagamento.estornadoEm ? ' · Estornado' : ''))));
    }
}

async function atualizarEncomenda(sufixo, metodo, corpo, mensagem) {
    const codigo = fichaAtual.codigo;
    const caminho = '/encomendas/' + encodeURIComponent(codigo) + '/' + sufixo;
    await api(caminho, metodo, corpo);
    const encomendas = await api('/encomendas');
    if (fichaAtual?.codigo === codigo) await abrirFicha(codigo);
    mostrarEncomendas(encomendas);
    comunicar(mensagem);
}

async function carregarPainel() {
    const [clientes, encomendas] = await Promise.all([api('/clientes/listar'), api('/encomendas')]);
    mostrarClientes(clientes);
    mostrarEncomendas(encomendas);
    elemento('login').reset();
    elemento('acesso').hidden = true;
    elemento('painel').hidden = false;
    elemento('sair').hidden = false;
    document.querySelector('[data-pagina="inicio"]').focus();
}

async function restaurarSessao() {
    const botaoEntrar = elemento('login').querySelector('[type="submit"]');
    botaoEntrar.disabled = true;
    try {
        await carregarPainel();
    } catch (erro) {
        if (erro.status !== 401 && erro.status !== 403) comunicar(erro.message, true);
    } finally {
        botaoEntrar.disabled = false;
    }
}

aoEnviar('login', async (dados) => {
    await api('/auth/sessao', 'POST', dados);
    try {
        await carregarPainel();
    } catch (erro) {
        if (erro.status === 403) {
            await api('/auth/sessao', 'DELETE');
            throw new Error('Acesso reservado a funcionários e administradores.');
        }
        throw erro;
    }
});

aoEnviar('cadastro', async (dados, formulario) => {
    await api('/auth/cadastro', 'POST', dados);
    elemento('login').elements.email.value = dados.email;
    formulario.reset();
    formulario.closest('details').open = false;
    comunicar('Conta de cliente criada.');
});

aoEnviar('criar-cliente', async (dados, formulario) => {
    const cliente = await api('/clientes', 'POST', dados);
    mostrarClientes(await api('/clientes/listar'));
    elemento('criar-encomenda').elements.clienteId.value = cliente.id;
    formulario.reset();
    comunicar('Cliente cadastrado.');
});

aoEnviar('criar-encomenda', async (dados) => {
    const itens = [...elemento('itens-formulario').children].map((item) => ({
        tipoProduto: item.querySelector('[name="tipoProduto"]').value,
        quantidade: Number(item.querySelector('[name="quantidade"]').value),
        personalizacao: item.querySelector('[name="personalizacao"]').value
    }));
    const encomenda = await api('/encomendas', 'POST', {
        clienteId: Number(dados.clienteId), canalOrigem: dados.canalOrigem,
        dataSolicitada: dados.dataSolicitada, itens
    });
    reiniciarEncomenda();
    requisicaoFicha++;
    elemento('filtro-status').value = '';
    mostrarEncomendas([encomenda, ...encomendasCadastradas]);
    ativarPagina('encomendas');
    apresentarFicha(encomenda, { totalPago: 0, saldoEmAberto: null, pagamentos: [] }, true);
    comunicar('Encomenda cadastrada.');
});

aoEnviar('aprovar', async (dados) => atualizarEncomenda('aprovacao', 'PATCH', {
    precoBruto: Number(dados.precoBruto), desconto: Number(dados.desconto),
    prazoPrometido: dados.prazoPrometido, inicioPlanejadoEm: dados.inicioPlanejadoEm,
    limiteAlteracao: dados.limiteAlteracao
}, 'Encomenda aprovada.'));
aoEnviar('preparo', async () => atualizarEncomenda('preparo', 'PATCH', {
    alteracoesConsultadas: fichaAtual.numeroAlteracoes
}, 'Preparo confirmado.'));
aoEnviar('producao', async () => atualizarEncomenda('producao', 'PATCH', undefined, 'Produção iniciada.'));
aoEnviar('pronta', async () => atualizarEncomenda('pronta', 'PATCH', undefined, 'Encomenda pronta.'));
aoEnviar('entrega', async (dados) => atualizarEncomenda('entrega', 'PATCH', dados, 'Entrega registrada.'));
aoEnviar('cancelamento', async (dados, formulario) => {
    await atualizarEncomenda('cancelamento', 'PATCH', dados, 'Encomenda cancelada.');
    formulario.reset();
});

aoEnviar('registrar-pagamento', async (dados, formulario) => {
    const valor = Number(dados.valor);
    const assinatura = [fichaAtual.codigo, valor, dados.forma].join('|');
    if (chavePagamento?.assinatura !== assinatura) {
        chavePagamento = { assinatura, valor: crypto.randomUUID() };
    }
    await atualizarEncomenda('pagamentos', 'POST', {
        chaveOperacao: chavePagamento.valor, valor, forma: dados.forma
    }, 'Pagamento registrado.');
    chavePagamento = undefined;
    formulario.reset();
});

elemento('sair').addEventListener('click', async () => {
    const botao = elemento('sair');
    botao.disabled = true;
    try {
        await api('/auth/sessao', 'DELETE');
        voltarAoLogin();
    } catch (erro) {
        comunicar(erro.message, true);
    } finally {
        botao.disabled = false;
    }
});
elemento('adicionar-item').addEventListener('click', () => adicionarItem().querySelector('input').focus());
const filtroStatus = elemento('filtro-status');
for (const [status, rotulo] of Object.entries(statusEncomenda)) filtroStatus.add(new Option(rotulo, status));
filtroStatus.addEventListener('change', () => {
    comunicar('');
    fecharFicha();
    renderizarEncomendas();
});
for (const botao of document.querySelectorAll('[data-pagina]')) {
    botao.addEventListener('click', () => ativarPagina(botao.dataset.pagina));
}
adicionarItem();
atualizarDatasMinimas();
document.addEventListener('focusin', atualizarDatasMinimas);
restaurarSessao();

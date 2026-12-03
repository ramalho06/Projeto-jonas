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
const canais = { WHATSAPP: 'WhatsApp', INSTAGRAM: 'Instagram', PRESENCIAL: 'Presencial', TELEFONE: 'Telefone', PORTAL: 'Portal' };
// rótulos das mudanças de status no período, na ordem do fluxo
const mudancasDoPeriodo = {
    APROVADA: 'Aprovadas', EM_PRODUCAO: 'Em produção', PRONTA: 'Prontas', ENTREGUE: 'Entregues',
    CANCELADA: 'Canceladas', REPROVADA: 'Reprovadas'
};
const statusAlteracao = {
    PENDENTE: 'Aguardando análise', AGUARDANDO_CONCORDANCIA: 'Aguardando concordância do cliente',
    AUTORIZADA: 'Autorizada, pronta para aplicar', APLICADA: 'Aplicada', REJEITADA: 'Rejeitada',
    EXPIRADA: 'Expirada', CANCELADA: 'Cancelada'
};
const formas = { PIX: 'Pix', DINHEIRO: 'Dinheiro', CARTAO: 'Cartão', TRANSFERENCIA: 'Transferência', OUTRA: 'Outra' };

let fichaAtual;
let pagamentosDaFicha;
let alteracoesDaFicha = [];
let chavePagamento;
let requisicaoFicha = 0;
let encomendasCadastradas = [];
let materiaisCadastrados = [];

const temporizadoresDeMensagem = new WeakMap();

function comunicar(texto, erro = false, duracao = 0) {
    // com um modal aberto, a mensagem precisa aparecer dentro dele
    const mensagem = document.querySelector('dialog[open] .mensagem') || elemento('mensagem');

    clearTimeout(temporizadoresDeMensagem.get(mensagem));
    temporizadoresDeMensagem.delete(mensagem);

    mensagem.textContent = texto;
    mensagem.classList.toggle('erro', erro);
    mensagem.hidden = !texto;

    if (texto && !erro && duracao > 0) {
        const temporizador = setTimeout(() => {
            mensagem.hidden = true;
            mensagem.textContent = '';
            temporizadoresDeMensagem.delete(mensagem);
        }, duracao);

        temporizadoresDeMensagem.set(mensagem, temporizador);
    }
}

// Aviso antes de qualquer mudança, reaproveitável em qualquer aba. Resolve true só se a pessoa confirmar.
// Uso: if (!await confirmar('Cancelar a encomenda X?', 'Cancelar encomenda', true)) return;
// perigo = true deixa o botão de confirmar vermelho (ações destrutivas, como desativar ou cancelar).
function confirmar(texto, rotulo, perigo = false) {
    const modal = elemento('modal-confirmacao');
    elemento('texto-confirmacao').textContent = texto;
    const botao = modal.querySelector('[value="confirmar"]');
    botao.textContent = rotulo;
    botao.classList.toggle('perigo-forte', perigo);
    modal.returnValue = '';
    modal.showModal();
    return new Promise((resolve) => {
        modal.addEventListener('close', () => resolve(modal.returnValue === 'confirmar'), { once: true });
    });
}

function fecharModais() {
    for (const modal of document.querySelectorAll('dialog[open]')) modal.close();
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
        erro.codigo = dados?.codigo;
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
                || id === 'criar-encomenda' && !cadastroEncomendaDisponivel();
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
    limparEstoque();
    fecharFicha();
    encomendasCadastradas = [];
    elemento('filtro-status').value = '';
    elemento('painel').hidden = true;
    elemento('sair').hidden = true;
    elemento('acesso').hidden = false;
    for (const id of ['ficha-dados', 'ficha-itens', 'lista-encomendas', 'lista-clientes', 'pagamentos-lista']) {
        elemento(id).replaceChildren();
    }
    document.querySelector('[data-pagina="funcionarios"]').hidden = true;
    fecharModais();
    for (const id of ['cartoes-movimento', 'cartoes-valores', 'lista-canais', 'lista-situacao']) {
        elemento(id).replaceChildren();
    }
    elemento('bloco-valores').hidden = true;
    elemento('periodo-indicadores').textContent = '';
    periodoEscolhido = false;
    elemento('lista-funcionarios').replaceChildren();
    for (const id of ['login', 'criar-cliente', 'filtro-funcionarios', 'filtro-indicadores', 'solicitar-alteracao', 'aprovar', 'preparo', 'registrar-pagamento', 'entrega', 'cancelamento']) {
        elemento(id).reset();
    }
    materiaisCadastrados = [];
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
    elemento('salvar-encomenda').disabled = !cadastroEncomendaDisponivel();
    elemento('encomenda-sem-cliente').hidden = clientes.length > 0;
}

function preencherSeletorMaterial(seletor) {
    const selecionado = seletor.value;
    seletor.replaceChildren(new Option('Selecione um material', ''));

    for (const material of materiaisCadastrados) {
        seletor.add(new Option(material.nome, material.id));
    }

    if ([...seletor.options].some((opcao) => opcao.value === selecionado)) {
        seletor.value = selecionado;
    }
}

function cadastroEncomendaDisponivel() {
    const clientes = elemento('criar-encomenda').elements.clienteId;
    return clientes.options.length > 1 && materiaisCadastrados.length > 0;
}

function mostrarMateriaisDaEncomenda(materiais) {
    materiaisCadastrados = materiais;
    for (const seletor of elemento('itens-formulario').querySelectorAll('[name="materialId"]')) {
        preencherSeletorMaterial(seletor);
    }
    elemento('encomenda-sem-material').hidden = materiais.length > 0;
    elemento('salvar-encomenda').disabled = !cadastroEncomendaDisponivel();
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
    pagamentosDaFicha = undefined;
    alteracoesDaFicha = [];
    chavePagamento = undefined;
    requisicaoFicha++;
    elemento('ficha-vazia').hidden = false;
    elemento('ficha-conteudo').hidden = true;
    destacarFicha();
}

function adicionarItem() {
    const lista = elemento('itens-formulario');
    const item = elemento('modelo-item').content.firstElementChild.cloneNode(true);
    preencherSeletorMaterial(item.querySelector('[name="materialId"]'));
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
    // os campos marcados (como o período do painel) aceitam datas passadas
    for (const campo of document.querySelectorAll('input[type="date"]:not([data-qualquer-data])')) {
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
    const [encomenda, pagamentos, alteracoes] = await Promise.all([
        api(caminho), api(caminho + '/pagamentos'), api(caminho + '/alteracoes')
    ]);
    if (ordem !== requisicaoFicha) return;
    apresentarFicha(encomenda, pagamentos, focarFicha, alteracoes);
}

function apresentarFicha(encomenda, pagamentos, focarFicha, alteracoes = alteracoesDaFicha) {
    if (fichaAtual?.codigo !== encomenda.codigo) {
        for (const id of ['aprovar', 'preparo', 'registrar-pagamento', 'entrega', 'cancelamento', 'solicitar-alteracao']) {
            elemento(id).reset();
        }
        chavePagamento = undefined;
    }
    fichaAtual = encomenda;
    pagamentosDaFicha = pagamentos;
    alteracoesDaFicha = alteracoes;
    mostrarFicha(encomenda, pagamentos);
    mostrarAlteracoes(encomenda, alteracoes);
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
    elemento('ficha-itens').replaceChildren(...encomenda.itens.map((item) => {
        const descricao = item.quantidade + ' × ' + item.tipoProduto + ' — ' + item.personalizacao;
        const material = item.material ? ' · Material de estoque ' + item.material.nome : '';
        return criarElemento('li', descricao + material);
    }));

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

function descreverAlteracao(alteracao) {
    const partes = [];
    if (alteracao.precoProposto != null) partes.push('Novo preço total: ' + moeda.format(alteracao.precoProposto));
    if (alteracao.prazoProposto) partes.push('Novo prazo prometido: ' + formatarData(alteracao.prazoProposto));
    if (alteracao.quantidadeProposta != null) partes.push(alteracao.item + ': quantidade ' + alteracao.quantidadeProposta);
    if (alteracao.personalizacaoProposta) partes.push(alteracao.item + ': personalização "' + alteracao.personalizacaoProposta + '"');
    return partes;
}

function botaoDeAlteracao(rotulo, classe, acao) {
    const botao = criarElemento('button', rotulo, classe);
    botao.type = 'button';
    botao.addEventListener('click', () => acao(botao));
    return botao;
}

// Cada etapa pede confirmação antes de mudar a solicitação, como as demais mudanças do painel.
async function executarAlteracao(botao, aviso, rotulo, perigo, sufixo, corpo, mensagem) {
    if (!await confirmar(aviso, rotulo, perigo)) return;
    botao.disabled = true;
    comunicar('');
    try {
        await atualizarEncomenda('alteracoes/' + sufixo, 'PATCH', corpo, mensagem);
    } catch (erro) {
        comunicar(erro.message, true);
    } finally {
        botao.disabled = false;
    }
}

function acoesDaAlteracao(alteracao) {
    const acoes = criarElemento('div', '', 'alteracao-acoes');
    const id = alteracao.id;
    if (alteracao.status === 'PENDENTE') {
        const campo = document.createElement('textarea');
        campo.rows = 2;
        campo.required = true;
        campo.setAttribute('aria-label', 'Justificativa da análise');
        campo.placeholder = 'Justificativa da análise';
        const justificar = (botao, aviso, rotulo, perigo, sufixo, mensagem) => {
            if (!campo.reportValidity()) return;
            executarAlteracao(botao, aviso, rotulo, perigo, sufixo, { justificativa: campo.value }, mensagem);
        };
        acoes.append(campo,
            botaoDeAlteracao('Autorizar', '', (botao) => justificar(botao,
                'Autorizar este pedido? Se ele mudar preço ou prazo, ainda vai precisar da concordância do cliente.',
                'Autorizar', false, id + '/autorizacao', 'Pedido de alteração autorizado.')),
            botaoDeAlteracao('Rejeitar', 'perigo-forte', (botao) => justificar(botao,
                'Rejeitar este pedido? A encomenda continua como está.', 'Rejeitar', true, id + '/rejeicao',
                'Pedido de alteração rejeitado.')));
    } else if (alteracao.status === 'AGUARDANDO_CONCORDANCIA') {
        acoes.append(botaoDeAlteracao('Registrar concordância do cliente', '', (botao) => executarAlteracao(botao,
            'Confirmar que o cliente concordou com o novo preço ou prazo?', 'Cliente concordou', false,
            id + '/concordancia', undefined, 'Concordância do cliente registrada.')));
    } else if (alteracao.status === 'AUTORIZADA') {
        acoes.append(botaoDeAlteracao('Aplicar alteração', '', (botao) => executarAlteracao(botao,
            'Aplicar a alteração na encomenda? A ficha passa a valer com os novos dados, e a confirmação de leitura '
            + 'e a conferência de materiais precisam ser feitas de novo antes da produção.',
            'Aplicar alteração', false, id + '/aplicacao', undefined, 'Alteração aplicada na encomenda.')));
    }
    return acoes;
}

// Pedidos de alteração só valem com a encomenda aprovada e até a véspera do início planejado.
function mostrarAlteracoes(encomenda, alteracoes) {
    const aprovada = encomenda.status === 'APROVADA';
    const hoje = calendarioOperacao.format(new Date());
    const dentroDoPrazo = aprovada && hoje < encomenda.inicioPlanejadoEm;
    elemento('alteracoes').hidden = !aprovada && !alteracoes.length;
    elemento('solicitar-alteracao').hidden = !dentroDoPrazo;
    if (aprovada) {
        const vespera = new Date(encomenda.inicioPlanejadoEm + 'T12:00:00');
        vespera.setDate(vespera.getDate() - 1);
        elemento('alteracoes-prazo').textContent = (dentroDoPrazo
            ? 'Pedidos de alteração podem ser registrados até ' : 'O prazo para pedir alterações terminou em ')
            + dataLocal.format(vespera) + ', véspera do início planejado.';
    } else {
        elemento('alteracoes-prazo').textContent = 'Alterações só podem ser pedidas com a encomenda aprovada.';
    }

    const itens = elemento('solicitar-alteracao').elements.itemId;
    const selecionado = itens.value;
    itens.replaceChildren(new Option('Nenhum item', ''), ...encomenda.itens.map((item, indice) =>
        new Option('Item ' + (indice + 1) + ' — ' + item.tipoProduto + ' (' + item.quantidade + ')', item.id)));
    itens.value = [...itens.options].some((opcao) => opcao.value === selecionado) ? selecionado : '';

    elemento('lista-alteracoes').replaceChildren(...alteracoes.map((alteracao) => {
        const cartaoAlteracao = criarElemento('div', '', 'alteracao');
        const cabecalho = criarElemento('div', '', 'ficha-cabecalho');
        cabecalho.append(criarElemento('strong', 'Pedido de ' + dataLocal.format(new Date(alteracao.solicitadaEm))
            + ' · ' + canais[alteracao.canal] + ' · registrado por ' + alteracao.registradaPor),
            criarElemento('span', statusAlteracao[alteracao.status], 'estado'));
        const mudancas = criarElemento('ul');
        mudancas.append(...descreverAlteracao(alteracao).map((parte) => criarElemento('li', parte)));
        cartaoAlteracao.append(cabecalho, mudancas);
        if (alteracao.analisadaPor) {
            cartaoAlteracao.append(criarElemento('small', 'Analisado por ' + alteracao.analisadaPor + ': '
                + alteracao.justificativa));
        }
        // fora do prazo o backend recusa toda etapa (analisar, concordar, aplicar), então nenhuma ação aparece
        if (dentroDoPrazo) cartaoAlteracao.append(acoesDaAlteracao(alteracao));
        return cartaoAlteracao;
    }));
    if (!alteracoes.length) elemento('lista-alteracoes').append(criarElemento('p', 'Nenhum pedido de alteração.'));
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

function cartao(rotulo, valor) {
    const novo = criarElemento('div', '', 'cartao');
    novo.append(criarElemento('span', rotulo), criarElemento('strong', String(valor)));
    return novo;
}

// Barras horizontais proporcionais ao maior valor da lista; o número fica escrito ao lado.
function mostrarBarras(lista, linhas, vazio) {
    const maior = Math.max(1, ...linhas.map(({ quantidade }) => quantidade));
    lista.replaceChildren(...linhas.map(({ rotulo, quantidade }) => {
        const linha = criarElemento('div', '', 'barra');
        const trilho = criarElemento('span', '', 'trilho');
        const preenchido = criarElemento('span', '', 'preenchido');
        preenchido.style.width = (quantidade / maior * 100) + '%';
        trilho.append(preenchido);
        trilho.setAttribute('aria-hidden', 'true');
        linha.append(criarElemento('span', rotulo), trilho, criarElemento('strong', String(quantidade)));
        return linha;
    }));
    if (!linhas.length) lista.append(criarElemento('p', vazio));
}

// Enquanto ninguém aplica um filtro, a API decide o período (últimos 30 dias), que avança com o calendário.
let periodoEscolhido = false;

async function carregarIndicadores() {
    const formulario = elemento('filtro-indicadores');
    const parametros = new URLSearchParams();
    if (periodoEscolhido) {
        parametros.set('inicio', formulario.elements.inicio.value);
        parametros.set('fim', formulario.elements.fim.value);
    }
    const dados = await api('/indicadores?' + parametros);
    formulario.elements.inicio.value = dados.inicio;
    formulario.elements.fim.value = dados.fim;
    elemento('periodo-indicadores').textContent =
        'Período de ' + formatarData(dados.inicio) + ' a ' + formatarData(dados.fim) + '.';

    elemento('cartoes-movimento').replaceChildren(cartao('Cadastradas', dados.cadastradas),
        ...Object.entries(mudancasDoPeriodo).map(([status, rotulo]) => cartao(rotulo, dados.mudancasDeStatus[status])));

    // a API só manda valores para o administrador
    elemento('bloco-valores').hidden = !dados.valores;
    if (dados.valores) {
        const { vendido, recebido, valorMedioPorPedido } = dados.valores;
        elemento('cartoes-valores').replaceChildren(cartao('Vendido (aprovado)', moeda.format(vendido)),
            cartao('Recebido', moeda.format(recebido)),
            cartao('Valor médio por pedido', valorMedioPorPedido === null ? '—' : moeda.format(valorMedioPorPedido)));
    }

    mostrarBarras(elemento('lista-canais'),
        dados.canais.map(({ canal, quantidade }) => ({ rotulo: canais[canal], quantidade })),
        'Nenhuma encomenda cadastrada no período.');
    mostrarBarras(elemento('lista-situacao'),
        Object.entries(dados.situacaoAtual).map(([status, quantidade]) => ({ rotulo: statusEncomenda[status], quantidade })),
        'Nenhuma encomenda cadastrada.');
}

async function carregarPainel() {
    const [usuario, clientes, encomendas, materiais] = await Promise.all([
        api('/auth/sessao'), api('/clientes/listar'), api('/encomendas'), api('/materiais')
    ]);
    const administrador = usuario.perfil === 'ADMINISTRADOR';
    // só esconde a aba; quem barra o funcionário é o 403 do backend
    document.querySelector('[data-pagina="funcionarios"]').hidden = !administrador;
    // a lista de funcionários não pode impedir o admin de entrar no painel
    if (administrador) carregarFuncionarios().catch((erro) => comunicar(erro.message, true));
    carregarIndicadores().catch((erro) => comunicar(erro.message, true));
    mostrarClientes(clientes);
    mostrarMateriaisDaEncomenda(materiais);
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

let funcionarioEmEdicao;

async function carregarFuncionarios() {
    const filtro = new FormData(elemento('filtro-funcionarios'));
    const parametros = new URLSearchParams();
    if (filtro.get('nome').trim()) parametros.set('nome', filtro.get('nome').trim());
    if (filtro.get('ativo')) parametros.set('ativo', filtro.get('ativo'));
    const funcionarios = await api('/usuarios/funcionarios?' + parametros);
    const lista = elemento('lista-funcionarios');
    lista.replaceChildren(...funcionarios.map((funcionario) => {
        const linha = criarElemento('div', '', 'registro');
        const dados = criarElemento('div');
        dados.append(criarElemento('strong', funcionario.nome), document.createElement('br'),
            criarElemento('small', funcionario.email));
        const acoes = criarElemento('div', '', 'acoes-registro');
        acoes.append(criarElemento('span', funcionario.ativo ? 'Ativo' : 'Inativo', 'estado'), menuDoFuncionario(funcionario));
        linha.append(dados, acoes);
        return linha;
    }));
    elemento('funcionarios-vazios').hidden = funcionarios.length > 0;
}

// Menu "…" da linha: Editar abre o modal de edição; Desativar (em vermelho) ou Reativar pede confirmação.
function menuDoFuncionario(funcionario) {
    const menu = criarElemento('details', '', 'menu-acoes');
    const abrir = criarElemento('summary', '…');
    abrir.dataset.id = funcionario.id;
    abrir.setAttribute('aria-label', 'Ações de ' + funcionario.nome);
    const opcoes = criarElemento('div', '', 'menu-opcoes');
    const editar = criarElemento('button', 'Editar');
    const alternar = criarElemento('button', funcionario.ativo ? 'Desativar' : 'Reativar', funcionario.ativo ? 'perigo' : '');
    for (const [botao, acao] of [[editar, abrirEdicaoFuncionario], [alternar, alterarSituacao]]) {
        botao.type = 'button';
        botao.addEventListener('click', () => {
            menu.open = false;
            abrir.focus(); // o modal devolve o foco aqui ao fechar
            acao(funcionario);
        });
    }
    opcoes.append(editar, alternar);
    menu.append(abrir, opcoes);
    return menu;
}

function abrirEdicaoFuncionario(funcionario) {
    funcionarioEmEdicao = funcionario;
    const formulario = elemento('editar-funcionario');
    formulario.elements.nome.value = funcionario.nome;
    formulario.elements.email.value = funcionario.email;
    comunicar('');
    elemento('modal-editar-funcionario').showModal();
}

// Fecha o modal, recarrega a lista e devolve o foco ao menu da mesma pessoa (ou à lista, se o filtro a escondeu).
async function concluirEdicao(id, mensagem) {
    fecharModais();
    await carregarFuncionarios();
    const lista = elemento('lista-funcionarios');
    (lista.querySelector('[data-id="' + id + '"]') || lista).focus();
    comunicar(mensagem);
}

aoEnviar('filtro-funcionarios', carregarFuncionarios);

aoEnviar('criar-funcionario', async (dados, formulario) => {
    const funcionario = await api('/usuarios/funcionarios', 'POST', dados);
    formulario.reset();
    fecharModais();
    await carregarFuncionarios();
    comunicar('Funcionário ' + funcionario.nome + ' cadastrado.');
});

aoEnviar('editar-funcionario', async (dados) => {
    const funcionario = funcionarioEmEdicao;
    const confirmado = await confirmar('Salvar as alterações de ' + funcionario.nome + '? Se o e-mail mudar, '
        + 'o próximo login dessa conta passa a usar o novo e-mail.', 'Salvar alterações');
    if (!confirmado) return;
    const atualizado = await api('/usuarios/funcionarios/' + funcionario.id, 'PATCH', dados);
    await concluirEdicao(funcionario.id, 'Dados de ' + atualizado.nome + ' atualizados.');
});

async function alterarSituacao(funcionario) {
    const aviso = funcionario.ativo
        ? 'Desativar ' + funcionario.nome + '? A conta perde o acesso ao painel na hora, mesmo no meio de uma tela.'
        : 'Reativar ' + funcionario.nome + '? A conta volta a acessar o painel com a senha atual.';
    if (!await confirmar(aviso, funcionario.ativo ? 'Desativar' : 'Reativar', funcionario.ativo)) return;
    comunicar('');
    try {
        const atualizado = await api('/usuarios/funcionarios/' + funcionario.id + '/situacao', 'PATCH',
            { ativo: !funcionario.ativo });
        await concluirEdicao(funcionario.id,
            'A conta de ' + atualizado.nome + (atualizado.ativo ? ' foi reativada.' : ' foi desativada e perdeu o acesso.'));
    } catch (erro) {
        comunicar(erro.message, true);
    }
}

// Fecha o menu "…" aberto ao clicar fora, ao levar o foco para fora com Tab ou ao apertar Esc.
// focusin (e não focusout): no Safari o clique não foca o botão, e o focusout fecharia o menu antes do clique.
function fecharMenusFora(evento) {
    for (const menu of document.querySelectorAll('.menu-acoes[open]')) {
        if (!menu.contains(evento.target)) menu.open = false;
    }
}
document.addEventListener('click', fecharMenusFora);
document.addEventListener('focusin', fecharMenusFora);
document.addEventListener('keydown', (evento) => {
    const menu = document.querySelector('.menu-acoes[open]');
    if (evento.key !== 'Escape' || !menu) return;
    menu.open = false;
    menu.querySelector('summary').focus();
});

elemento('abrir-funcionario').addEventListener('click', () => {
    comunicar('');
    elemento('modal-funcionario').showModal();
});
for (const id of ['modal-funcionario', 'modal-editar-funcionario']) {
    const modal = elemento(id);
    modal.querySelector('[data-fechar]').addEventListener('click', () => modal.close());
    modal.addEventListener('close', () => {
        modal.querySelector('form').reset();
        modal.querySelector('.mensagem').hidden = true;
    });
}

aoEnviar('criar-encomenda', async (dados) => {
    const itens = [...elemento('itens-formulario').children].map((item) => ({
        tipoProduto: item.querySelector('[name="tipoProduto"]').value,
        quantidade: Number(item.querySelector('[name="quantidade"]').value),
        personalizacao: item.querySelector('[name="personalizacao"]').value,
        materialId: Number(item.querySelector('[name="materialId"]').value)
    }));
    const encomenda = await api('/encomendas', 'POST', {
        clienteId: Number(dados.clienteId), canalOrigem: dados.canalOrigem,
        dataSolicitada: dados.dataSolicitada, itens
    });
    fecharModais();
    reiniciarEncomenda();
    requisicaoFicha++;
    elemento('filtro-status').value = '';
    mostrarEncomendas([encomenda, ...encomendasCadastradas]);
    ativarPagina('encomendas');
    apresentarFicha(encomenda, { totalPago: 0, saldoEmAberto: null, pagamentos: [] }, true, []);
    comunicar('Encomenda cadastrada.');
});

aoEnviar('filtro-indicadores', async () => {
    periodoEscolhido = true;
    await carregarIndicadores();
});

elemento('abrir-encomenda').addEventListener('click', () => {
    comunicar('');
    elemento('modal-encomenda').showModal();
});
elemento('modal-encomenda').querySelector('[data-fechar]').addEventListener('click', fecharModais);
elemento('modal-encomenda').addEventListener('close', () => {
    reiniciarEncomenda();
    elemento('modal-encomenda').querySelector('.mensagem').hidden = true;
});

aoEnviar('aprovar', async (dados) => atualizarEncomenda('aprovacao', 'PATCH', {
    precoBruto: Number(dados.precoBruto), desconto: Number(dados.desconto),
    prazoPrometido: dados.prazoPrometido, inicioPlanejadoEm: dados.inicioPlanejadoEm
}, 'Encomenda aprovada.'));
aoEnviar('solicitar-alteracao', async (dados, formulario) => {
    const numeroOuNulo = (valor) => (valor === '' ? null : Number(valor));
    await atualizarEncomenda('alteracoes', 'POST', {
        canal: dados.canal, precoProposto: numeroOuNulo(dados.precoProposto), prazoProposto: dados.prazoProposto || null,
        itemId: numeroOuNulo(dados.itemId), quantidadeProposta: numeroOuNulo(dados.quantidadeProposta),
        personalizacaoProposta: dados.personalizacaoProposta.trim() || null
    }, 'Pedido de alteração registrado.');
    formulario.reset();
});
aoEnviar('preparo', async () => atualizarEncomenda('preparo', 'PATCH', {
    alteracoesConsultadas: fichaAtual.numeroAlteracoes
}, 'Preparo confirmado.'));
aoEnviar('producao', async () => {
    const codigo = fichaAtual.codigo;
    const caminho = '/encomendas/' + encodeURIComponent(codigo) + '/producao';
    let encomenda;
    let mensagem = 'Produção iniciada.';

    try {
        encomenda = await api(caminho, 'PATCH');
    } catch (erro) {
        if (erro.codigo !== 'ESTOQUE_INSUFICIENTE') throw erro;
        if (fichaAtual?.codigo !== codigo) return;

        const confirmou = await confirmar(
            'Faltam materiais para esta encomenda. O estoque vai baixar o que estiver '
            + 'disponível e registrar o restante como pendente.',
            'Iniciar mesmo assim'
        );
        if (!confirmou || fichaAtual?.codigo !== codigo) return;

        encomenda = await api(caminho + '?confirmarFalta=true', 'PATCH');
        mensagem = 'Produção iniciada. Consulte as pendências de material no estoque.';
    }

    mostrarEncomendas(encomendasCadastradas.map((registro) =>
        registro.codigo === codigo ? { ...registro, status: encomenda.status } : registro
    ));

    if (fichaAtual?.codigo === codigo) {
        requisicaoFicha++;
        apresentarFicha(encomenda, pagamentosDaFicha);
    }
    comunicar(mensagem);
});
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
    botao.addEventListener('click', () => {
        ativarPagina(botao.dataset.pagina);
        // os números mudam a cada ação nas outras abas
        if (botao.dataset.pagina === 'inicio') carregarIndicadores().catch((erro) => comunicar(erro.message, true));
    });
}
adicionarItem();
atualizarDatasMinimas();
document.addEventListener('focusin', atualizarDatasMinimas);
restaurarSessao();

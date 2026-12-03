const tiposDeMovimento = {
    ENTRADA: 'Entrada',
    SAIDA: 'Saída',
    PERDA: 'Perda',
    CONSUMO: 'Consumo'
};

const numeroEstoque = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 3 });
const dataMovimento = new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short', timeStyle: 'short', timeZone: 'America/Fortaleza'
});

let materialSelecionadoId = null;
let versaoEstoque = 0;
let versaoExtrato = 0;

function quantidadeEstoque(valor) {
    return numeroEstoque.format(valor);
}

function limparEstoque() {
    versaoEstoque++;
    versaoExtrato++;
    materialSelecionadoId = null;
    elemento('ficha-material').hidden = true;
    elemento('estoque-carregando').hidden = true;

    for (const id of ['lista-materiais', 'extrato-material', 'lista-pendencias-estoque']) {
        elemento(id).replaceChildren();
    }
    for (const id of ['criar-material', 'renomear-material', 'movimentar-material']) {
        elemento(id).reset();
    }
}

async function carregarEstoque() {
    const versao = ++versaoEstoque;
    elemento('estoque-carregando').hidden = false;

    try {
        const [materiais, pendencias] = await Promise.all([
            api('/materiais'), api('/materiais/pendencias')
        ]);
        if (versao !== versaoEstoque) return;

        mostrarMateriaisDaEncomenda(materiais);
        renderizarMateriaisEstoque();
        renderizarPendenciasEstoque(pendencias);

        const selecionado = materiais.find((material) => material.id === materialSelecionadoId);
        if (selecionado) await abrirMaterialEstoque(selecionado);
    } finally {
        if (versao === versaoEstoque) elemento('estoque-carregando').hidden = true;
    }
}

function renderizarMateriaisEstoque() {
    const lista = elemento('lista-materiais');
    lista.replaceChildren();

    if (!materiaisCadastrados.length) {
        lista.append(criarElemento('p', 'Cadastre um material para começar.'));
    }

    for (const material of materiaisCadastrados) {
        const botao = criarElemento('button', '', 'registro');
        botao.type = 'button';
        botao.dataset.materialId = material.id;
        botao.setAttribute('aria-current', String(material.id === materialSelecionadoId));
        const sufixo = material.quantidadeDisponivel === 1 ? ' disponível' : ' disponíveis';
        botao.append(
            criarElemento('strong', material.nome),
            criarElemento('small', quantidadeEstoque(material.quantidadeDisponivel) + sufixo)
        );

        botao.addEventListener('click', () => {
            if (materialSelecionadoId === material.id) {
                fecharFichaMaterial();
                return;
            }

            abrirMaterialEstoque(material, true).catch((erro) => comunicar(erro.message, true));
        });
        lista.append(botao);
    }
}

function fecharFichaMaterial() {
    materialSelecionadoId = null;
    versaoExtrato++;
    elemento('ficha-material').hidden = true;

    for (const botao of elemento('lista-materiais').querySelectorAll('button')) {
        botao.setAttribute('aria-current', 'false');
    }
}

async function abrirMaterialEstoque(material, focar = false) {
    const versao = ++versaoExtrato;
    if (materialSelecionadoId !== material.id) elemento('movimentar-material').reset();

    materialSelecionadoId = material.id;
    for (const botao of elemento('lista-materiais').querySelectorAll('button')) {
        botao.setAttribute('aria-current', String(botao.dataset.materialId === String(material.id)));
    }

    elemento('ficha-material').hidden = false;
    elemento('titulo-material').textContent = material.nome;
    elemento('saldo-material').textContent =
        'Disponível ' + quantidadeEstoque(material.quantidadeDisponivel)
        + ' · Físico ' + quantidadeEstoque(material.quantidadeFisica)
        + ' · Reservado ' + quantidadeEstoque(material.quantidadeReservada);
    elemento('renomear-material').elements.nome.value = material.nome;

    const extrato = elemento('extrato-material');
    extrato.replaceChildren(criarElemento('p', 'Carregando movimentações…'));
    if (focar) elemento('titulo-material').focus();

    try {
        const movimentos = await api('/materiais/' + material.id + '/movimentacoes');
        if (versao !== versaoExtrato) return;

        extrato.replaceChildren();
        if (!movimentos.length) extrato.append(criarElemento('p', 'Nenhuma movimentação registrada.'));

        for (const movimento of movimentos) {
            const linha = criarElemento('div', '', 'registro');
            const titulo = tiposDeMovimento[movimento.tipo] + ' · ' + quantidadeEstoque(movimento.quantidade);
            const detalhes = dataMovimento.format(new Date(movimento.ocorridaEm))
                + (movimento.motivo ? ' · ' + movimento.motivo : '');
            linha.append(criarElemento('strong', titulo), criarElemento('small', detalhes));
            extrato.append(linha);
        }
    } catch (erro) {
        if (versao !== versaoExtrato) return;
        extrato.replaceChildren(criarElemento('p', 'Não foi possível carregar o extrato.'));
        throw erro;
    }
}

function renderizarPendenciasEstoque(pendencias) {
    const lista = elemento('lista-pendencias-estoque');
    lista.replaceChildren();

    if (!pendencias.length) lista.append(criarElemento('p', 'Nenhum item pendente.'));

    for (const pendencia of pendencias) {
        const linha = criarElemento('div', '', 'registro');
        const descricao = document.createElement('div');
        descricao.append(criarElemento('strong', pendencia.materialNome), document.createElement('br'),
            criarElemento('small', 'Encomenda ' + pendencia.encomendaCodigo), document.createElement('br'),
            criarElemento('small',
                'Faltam ' + quantidadeEstoque(pendencia.quantidadePendente)
                + ' · Disponível ' + quantidadeEstoque(pendencia.quantidadeDisponivel)));

        const botao = criarElemento('button', 'Dar baixa', 'secundario');
        botao.type = 'button';
        botao.disabled = pendencia.quantidadeDisponivel <= 0;
        botao.addEventListener('click', async () => {
            botao.disabled = true;
            comunicar('');
            try {
                const resultado = await api('/materiais/pendencias/' + pendencia.id + '/baixas', 'POST');
                const mensagem = resultado.quantidadePendente > 0
                    ? 'Baixa parcial registrada. Ainda faltam '
                        + quantidadeEstoque(resultado.quantidadePendente) + '.'
                    : 'Pendência quitada.';
                await atualizarEstoqueAposSalvar(mensagem);
            } catch (erro) {
                comunicar(erro.message, true);
                botao.disabled = false;
            }
        });

        linha.append(descricao, botao);
        lista.append(linha);
    }
}

async function atualizarEstoqueAposSalvar(mensagem, duracao = 0) {
    comunicar(mensagem, false, duracao);
    try {
        await carregarEstoque();
    } catch (erro) {
        if (!elemento('painel').hidden) {
            comunicar(mensagem + ' Reabra a aba Estoque para atualizar os dados.', true);
        }
    }
}

aoEnviar('criar-material', async (dados, formulario) => {
    await api('/materiais', 'POST', dados);
    formulario.reset();
    await atualizarEstoqueAposSalvar('Material cadastrado.');
});

aoEnviar('renomear-material', async (dados) => {
    await api('/materiais/' + materialSelecionadoId, 'PATCH', dados);
    await atualizarEstoqueAposSalvar('Nome atualizado.');
});

aoEnviar('movimentar-material', async (dados, formulario) => {
    await api('/materiais/' + materialSelecionadoId + '/movimentacoes', 'POST', {
        tipo: dados.tipo,
        quantidade: Number(dados.quantidade),
        motivo: dados.motivo
    });
    formulario.reset();
    await atualizarEstoqueAposSalvar('Movimentação registrada.', 3000);
});

aoEnviar('excluir-material', async () => {
    const material = materiaisCadastrados.find((item) => item.id === materialSelecionadoId);
    if (!material) return;

    const confirmou = await confirmar(
        'Excluir ' + material.nome + ' do catálogo? Se já houver histórico, o material será arquivado.',
        'Excluir material',
        true
    );
    if (!confirmou) return;

    await api('/materiais/' + material.id, 'DELETE');
    if (materialSelecionadoId === material.id) fecharFichaMaterial();
    await atualizarEstoqueAposSalvar('Material removido do catálogo.');
});

document.querySelector('[data-pagina="estoque"]').addEventListener('click', () => {
    comunicar('');
    carregarEstoque().catch((erro) => comunicar(erro.message, true));
});

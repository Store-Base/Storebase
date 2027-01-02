/** O que mudou em cada versão, na linguagem de quem usa. A mais nova primeiro. */
export interface Novidade {
  /** Só aparece para quem abre esta tela. Sem caminho, é para todos. */
  caminho?: string
  texto: string
}

export const NOVIDADES: { versao: string; data: string; itens: Novidade[] }[] = [
  {
    versao: '5.8.1',
    data: '2027-01-01',
    itens: [{ caminho: '/grafica/pedidos', texto: 'Pedidos gráficos vinculados a orçamentos, especificações e aprovação de versões da arte.' }, { caminho: '/grafica/fila', texto: 'Fila por prazo, produção e conferência antes da entrega.' }],
  },
  {
    versao: '5.8.0',
    data: '2026-12-31',
    itens: [{ caminho: '/construcao/materiais', texto: 'Rendimento dos produtos por unidade de venda, em unidades, metros, m² ou m³.' }, { caminho: '/construcao/obras', texto: 'Estimativas de materiais por obra com sobra, cálculo de quantidade e orçamento integrado.' }],
  },
  {
    versao: '5.7.1',
    data: '2026-12-31',
    itens: [{ caminho: '/academia/alunos', texto: 'Academia com matrículas vinculadas a assinaturas, controle de acesso e histórico de frequência.' }, { caminho: '/academia/aulas', texto: 'Agenda de aulas coletivas, reservas, capacidade e presenças.' }],
  },
  {
    versao: '5.7.0',
    data: '2026-12-31',
    itens: [{ caminho: '/salao/agenda', texto: 'Agenda de beleza com múltiplos serviços por profissional, bloqueios e atendimento ligado à ordem de serviço.' }, { caminho: '/salao/historico', texto: 'Histórico de atendimentos e lembretes de retorno dos clientes.' }],
  },
  {
    versao: '5.6.1',
    data: '2026-12-31',
    itens: [{ caminho: '/padaria/fornadas', texto: 'Padaria com agenda de fornadas, simulação de ingredientes, rendimento real e controle documental de validades.' }, { caminho: '/padaria/encomendas', texto: 'Encomendas personalizadas com agenda de retirada e entrega vinculada à venda do orçamento.' }],
  },
  {
    versao: '5.6.0',
    data: '2026-12-31',
    itens: [{ caminho: '/restaurante', texto: 'Restaurante e lanchonete com mesas, comandas, cardápio e fechamento integrado à venda.' }, { caminho: '/restaurante/cozinha', texto: 'Fila de preparo por setor, com pedidos pendentes, em preparo e prontos.' }],
  },
  {
    versao: '5.5.1',
    data: '2026-12-31',
    itens: [{ caminho: '/assistencia', texto: 'Assistência técnica com recepção de equipamentos, vistoria, testes de funcionamento, histórico e retornos em garantia ligados à OS.' }],
  },
  {
    versao: '5.5.0',
    data: '2026-12-31',
    itens: [{ caminho: '/oficina', texto: 'Oficina mecânica com veículo do cliente, recepção, vistoria, hodômetro, revisão, histórico e integração às ordens de serviço.' }],
  },
  {
    versao: '5.4.5',
    data: '2026-12-30',
    itens: [{ caminho: '/alugueis', texto: 'Aluguel por unidade, disponibilidade por período, reservas de clientes, retirada, devolução, prorrogação e histórico.' }],
  },
  {
    versao: '5.4.4',
    data: '2026-12-29',
    itens: [{ caminho: '/frota/pneus', texto: 'Controle individual de pneus, inspeções, instalação, retirada, rodízio, rodagem pelo hodômetro, alertas internos e descarte.' }],
  },
  {
    versao: '5.4.3',
    data: '2026-12-29',
    itens: [{ caminho: '/frota/multas', texto: 'Multas da frota com autuação, prazos declarados, contestação, pagamento registrado, histórico e arquivamento.' }],
  },
  {
    versao: '5.4.2',
    data: '2026-12-29',
    itens: [
      { caminho: '/frota/reservas', texto: 'Agende veículos e motoristas por horário, solicitante, destino e finalidade, com verificação de conflitos e histórico.' },
      { caminho: '/frota/saidas', texto: 'Escolha reservas vigentes ao registrar saídas; o sistema impede ocupar horários reservados.' },
    ],
  },
  {
    versao: '5.4.1',
    data: '2026-12-29',
    itens: [{ caminho: '/frota/rastreamento', texto: 'Posições declaradas por tentativa de entrega, etapas, coordenadas pontuais e link de acompanhamento com validade e revogação.' }],
  },
  {
    versao: '5.4.0',
    data: '2026-12-29',
    itens: [{ caminho: '/frota/entregas', texto: 'Entregas avulsas ou vinculadas à venda, programação, despacho por saída, tentativas, recebimento, cancelamento e histórico.' }],
  },
  {
    versao: '5.3.7',
    data: '2026-12-29',
    itens: [
      { caminho: '/frota/mapa', texto: 'Posições declaradas da frota por estado, histórico e comparação de preços pesquisados pela ANP por município, combustível e período.' },
    ],
  },
  {
    versao: '5.3.6',
    data: '2026-12-29',
    itens: [
      { caminho: '/frota/custos', texto: 'Custo operacional por veículo e por km, ranking, evolução mensal e desvalorização FIPE separada (com consulta pela BrasilAPI ou valor manual).' },
    ],
  },
  {
    versao: '5.3.5',
    data: '2026-12-29',
    itens: [
      { caminho: '/frota/saidas', texto: 'Saída e retorno de veículos com motorista, km, combustível, avarias e previsão de volta.' },
    ],
  },
  {
    versao: '5.3.4',
    data: '2026-12-28',
    itens: [
      { caminho: '/frota/vencimentos', texto: 'Documentos veiculares, status de pagamento, prazos e histórico de renovação.' },
    ],
  },
  {
    versao: '5.3.3',
    data: '2026-12-28',
    itens: [
      { caminho: '/frota/manutencoes', texto: 'Manutenções preventivas e corretivas, programação por data ou km, acompanhamento e custos por período.' },
    ],
  },
  {
    versao: '5.3.2',
    data: '2026-12-28',
    itens: [
      { caminho: '/frota/abastecimentos', texto: 'Histórico de abastecimentos, gasto com combustível, preço médio e consumo entre tanques cheios.' },
    ],
  },
  {
    versao: '5.3.1',
    data: '2026-12-28',
    itens: [
      { caminho: '/frota/motoristas', texto: 'Cadastro de motoristas com CNH, documentos adicionais e destaque para vencidos e próximos vencimentos.' },
    ],
  },
  {
    versao: '5.3.0',
    data: '2026-12-28',
    itens: [
      { caminho: '/frota/veiculos', texto: 'Frota da empresa com cadastro de veículos, busca, quilometragem, carga útil e situação.' },
    ],
  },
  {
    versao: '5.2.5',
    data: '2026-12-28',
    itens: [
      { texto: 'Tradução por funcionário: escolha Português, English ou Español em Configurações → Minhas preferências (ou no ícone de globo no alto e na tela de entrada). Telas e documentos fiscais permanecem em português.' },
    ],
  },
  {
    versao: '5.2.4',
    data: '2026-12-28',
    itens: [
      { caminho: '/assinaturas', texto: 'Módulo de Assinaturas (opcional por empresa): planos, adesão, cobranças automáticas em Contas a receber e DRE, uso por ciclo, troca, pausa, inadimplência e cancelamento.' },
      { caminho: '/assinaturas/caixa-mes', texto: 'Caixa do mês: entregue produtos recorrentes dos assinantes com baixa automática no estoque e no Kardex.' },
      { caminho: '/assinaturas/painel', texto: 'Painel de assinaturas com receita mensal recorrente (MRR), cancelamentos, atrasos e renovações (também na Agenda).' },
    ],
  },
  {
    versao: '5.2.1',
    data: '2026-12-28',
    itens: [
      { caminho: '/empresas', texto: 'Escolha o ramo de cada empresa e ligue só os módulos que ela usa.' },
      { texto: 'No menu, Produção, Relacionamento e Integrações agora são itens próprios; Boletos foi para Bancos e cartões.' },
    ],
  },
  {
    versao: '5.2.0',
    data: '2026-12-28',
    itens: [
      { caminho: '/configuracoes', texto: 'Produto e cliente podem ser um cadastro só para todas as empresas, com conferência dos repetidos antes de juntar.' },
    ],
  },
  {
    versao: '5.1.6',
    data: '2026-12-27',
    itens: [
      { caminho: '/vendas/nova', texto: 'Sinal, data de entrega e escolha do endereço no próprio pedido de venda.' },
      { caminho: '/clientes', texto: 'Mais de um endereço por cliente, cada um com um nome.' },
      { caminho: '/adiantamentos', texto: 'Adiantamentos de clientes e a fornecedores, com devolução do saldo.' },
    ],
  },
  {
    versao: '5.1.5',
    data: '2026-12-26',
    itens: [
      { caminho: '/notas/nfce', texto: 'Emita várias notas de uma vez, com a lista do que falhou.' },
      { caminho: '/faturas', texto: 'Feche vários pedidos do cliente em uma cobrança só.' },
      { caminho: '/pagar', texto: 'Conta acima do limite espera aprovação, e o pagamento aceita a data em que foi feito.' },
      { caminho: '/funcionarios', texto: 'Empreste uma tela a alguém por um tempo: ela fecha sozinha.' },
      { caminho: '/impressao-lote', texto: 'Imprima pedidos, ordens e notas em um PDF só, na ordem que quiser, e as etiquetas em abas próprias.' },
    ],
  },
  {
    versao: '5.1.3',
    data: '2026-12-26',
    itens: [
      { caminho: '/perdas', texto: 'Perdas e quebras: registre o que se perdeu, com motivo, foto e o custo no DRE.' },
      { caminho: '/fiscal/apuracao', texto: 'Apuração do mês: quanto de cada imposto recolher (simulação).' },
      { caminho: '/fiscal/sped', texto: 'SPED simulado, com cada linha traduzida e conferência.' },
      { caminho: '/fiscal/retencoes', texto: 'Retenções na nota de serviço: bruto, retido e líquido.' },
    ],
  },
  {
    versao: '5.1.2',
    data: '2026-12-26',
    itens: [
      { caminho: '/vendas', texto: 'Explicar o imposto: a conta de cada tributo no pedido de venda e na central de notas.' },
      { caminho: '/fiscal/consulta', texto: 'Consulta tributária, com substituição tributária e comparação de cenários.' },
      { caminho: '/fiscal/beneficios', texto: 'Benefícios fiscais com código, base legal e validade.' },
      { caminho: '/fiscal/auditoria', texto: 'Auditoria fiscal do cadastro, por gravidade.' },
      { caminho: '/fiscal/importar', texto: 'Matriz, alíquotas e benefícios por planilha, com prévia e desfazer.' },
      { caminho: '/fiscal/difal-compras', texto: 'DIFAL das compras de uso, consumo e ativo, com conta a pagar.' },
      { caminho: '/entradas', texto: 'Ao importar o XML, os impostos e totais da nota são conferidos.' },
    ],
  },
  {
    versao: '5.1.0',
    data: '2026-12-26',
    itens: [
      { caminho: '/produtos', texto: 'Venda em fração: escolha no produto quantas casas a quantidade aceita (1,5 kg, 0,25 m).' },
      { texto: 'A quantidade aceita vírgula no pedido de venda, no estoque, na entrada e nas outras telas.' },
    ],
  },
  {
    versao: '5.0.5',
    data: '2026-12-26',
    itens: [
      { caminho: '/painel-tv', texto: 'Painel de TV: os números da loja numa tela cheia, atualizando sozinho.' },
      { caminho: '/clientes/mapa', texto: 'Mapa de clientes por bairro e no mapa do Brasil, sem dados de ninguém.' },
      { caminho: '/devolucoes/motivos', texto: 'Motivos de devolução, com totais por produto e fornecedor.' },
      { caminho: '/clientes/lucro', texto: 'Lucro por cliente, com aviso quando falta o custo.' },
      { caminho: '/produtos', texto: 'Busca de livro pelo ISBN no cadastro do produto.' },
      { caminho: '/clientes', texto: 'Aviso quando o DDD do telefone não é do estado do endereço.' },
      { caminho: '/expectativas', texto: 'Expectativas da economia, pelo Banco Central.' },
      { caminho: '/despesas-fixas', texto: 'Reajuste pelo IPCA, INPC, IGP-M ou percentual seu.' },
    ],
  },
  {
    versao: '5.0.4',
    data: '2026-12-26',
    itens: [
      { caminho: '/configuracoes', texto: 'Recursos de venda: ligue só o que a sua empresa usa.' },
      { caminho: '/tela-cliente', texto: 'Tela do cliente no segundo monitor, aberta pelo pedido de venda ou pelo PDV.' },
      { caminho: '/vendas/repetidas', texto: 'Vendas que se repetem, com aviso no dia e pedido já preenchido.' },
      { caminho: '/orcamentos', texto: 'Versões do orçamento: compare e marque a que o cliente aprovou.' },
      { caminho: '/clientes/indicacoes', texto: 'Indicação de clientes, com crédito para quem indicou.' },
      { caminho: '/produtos/leve-junto', texto: '"Leve junto": sugestões na hora da venda.' },
      { caminho: '/vendas/retiradas', texto: 'Retirada aos poucos, com saldo e comprovante.' },
      { caminho: '/vendas/nova', texto: 'Combo na hora: junte itens do carrinho num preço só.' },
      { caminho: '/vendas/etiquetas-envio', texto: 'Etiquetas de envio em 10x15 ou A4.' },
    ],
  },
  {
    versao: '5.0.3',
    data: '2026-12-26',
    itens: [
      { texto: 'Resumo do dia na primeira entrada, conforme o seu acesso. Desligue em "Minhas preferências".' },
      { caminho: '/avisos', texto: 'Central de avisos: o que pede atenção, para quem, por onde e a que horas.' },
      { caminho: '/automacoes', texto: 'Automações "se isso, então aquilo", tarefas repetidas e relatórios gravados sozinhos numa pasta.' },
      { caminho: '/consumo', texto: 'Contas de consumo (luz, água, telefone) com limite e comparação com o ano anterior.' },
      { caminho: '/marcos', texto: 'Marcos do negócio, com aviso quando alcançados.' },
      { caminho: '/datas-comerciais', texto: 'Datas comerciais com lista de preparo e resultado contra o ano anterior.' },
      { caminho: '/pacote-contador', texto: 'O pacote do contador pode sair sozinho numa pasta depois do fechamento do mês.' },
    ],
  },
  {
    versao: '5.0.2',
    data: '2026-12-26',
    itens: [
      { caminho: '/notas/nfe', texto: 'NF-e e NFC-e em Vendas: importe o pedido de venda ou preencha à mão. Simuladas.' },
      { caminho: '/notas/nfse', texto: 'NFS-e simulada, pela ordem de serviço ou à mão.' },
      { caminho: '/ordens-servico', texto: 'Ordem de serviço com ficha, serviços, aprovação, histórico e as duas notas.' },
      { caminho: '/relatorios/servicos', texto: 'Relatório de serviços: mão de obra e ISS separados das peças.' },
      { texto: '"Venda" agora se chama "Pedido de venda".' },
    ],
  },
  {
    versao: '5.0.1',
    data: '2026-12-26',
    itens: [
      { texto: 'Em "Minhas preferências": temas de cores, letras maiores e botões mais espaçados, que seguem o seu login.' },
      { texto: 'Calculadora flutuante (Alt+K), tela dividida no computador e "Abertos por último" na busca.' },
      { texto: 'Linha do tempo com quem fez cada passo, e "Desfazer" por 10 minutos em exclusões e alterações simples.' },
      { caminho: '/orcamentos', texto: '"Abrir no meu e-mail", com o PDF para anexar.' },
      { caminho: '/ordens-servico', texto: 'Arraste os blocos do comprovante, do orçamento e da ordem de serviço, em "Personalizar".' },
      { caminho: '/configuracoes', texto: 'Histórico das configurações: veja o antes e o depois e volte atrás.' },
    ],
  },
  {
    versao: '5.0',
    data: '2026-12-26',
    itens: [
      { texto: 'Configurações agora em abas, com busca. Em "Minhas preferências" cada pessoa ajusta a sua tela.' },
      { caminho: '/calculadora-preco', texto: 'Calculadora de preço: do custo e da margem ao preço, ou o contrário.' },
      { caminho: '/parcelamento', texto: 'Simulador de parcelamento, com o que a loja recebe e quando.' },
      { caminho: '/produtos', texto: 'Curva ABC em cada produto, fora de linha, preço por horário e ficha em PDF.' },
      { caminho: '/produtos/repetidos', texto: 'Produtos repetidos pelo nome, para conferir.' },
      { texto: 'Quem tem a permissão pode ver o lucro durante o pedido de venda, no botão "Ver lucro".' },
    ],
  },
  {
    versao: '4.9.1',
    data: '2026-12-26',
    itens: [
      { caminho: '/fiscal/simulador-regime', texto: 'Simulador de regime: MEI, Simples, Presumido ou Real com os seus números, como estimativa.' },
      { caminho: '/fiscal/simulador-reforma', texto: 'Simulador da reforma: preço e lucro de cada produto até 2033.' },
      { caminho: '/fiscal/novidades', texto: 'Novidades fiscais, com fonte, cadastros a olhar e prazos na Agenda.' },
      { caminho: '/fiscal/preco-uf', texto: 'Preço por estado, mantendo o que a loja ganha, com tabela de preços.' },
    ],
  },
  {
    versao: '4.9',
    data: '2026-12-25',
    itens: [
      { caminho: '/dre', texto: 'Explicar o número: clique num total sublinhado do Dashboard, dos relatórios ou do DRE e veja de onde ele veio, até o pedido de venda.' },
      { caminho: '/previsao-falta', texto: 'Previsão de falta: quando cada produto acaba, quanto comprar e o pedido de compra.' },
      { caminho: '/relatorios/horarios', texto: 'Mapa de horários: em que dias e horas se vende mais.' },
      { caminho: '/calendario-financeiro', texto: 'Calendário financeiro: entradas, saídas e saldo previsto por dia.' },
      { caminho: '/notas-fornecedor', texto: 'Nota dos fornecedores por atraso, preço e devolução.' },
      { caminho: '/relatorios/retrospectiva', texto: 'Retrospectiva do ano, comparada com o anterior, com PDF.' },
    ],
  },
  {
    versao: '4.8',
    data: '2026-12-25',
    itens: [
      { caminho: '/boletos', texto: 'Boleto simulado, com código de barras e PDF, sem valor para pagamento.' },
      { caminho: '/cnab', texto: 'Remessa e retorno simulados, com baixa automática.' },
      { caminho: '/dre', texto: 'Ponto de equilíbrio no DRE e no Dashboard: quanto vender no mês e por dia.' },
      { caminho: '/centros-custo', texto: 'Gastos por veículo, obra ou setor, com rateio.' },
    ],
  },
  {
    versao: '4.7',
    data: '2026-12-25',
    itens: [
      { caminho: '/contas-bancarias', texto: 'Contas bancárias com extrato e transferências entre o caixa e o banco, e a lista de bancos pelo nome.' },
      { caminho: '/conciliacao', texto: 'Conciliação: importe o extrato OFX do banco e compare com o sistema.' },
      { caminho: '/maquininhas', texto: 'Maquininhas com taxa e prazo, e o valor líquido a receber de cada pedido de venda no cartão.' },
      { caminho: '/cartao-empresa', texto: 'Cartão de crédito da empresa: compras, fatura e vencimento.' },
      { caminho: '/contas-bancarias', texto: 'Saldos das contas e empresas no Dashboard.' },
    ],
  },
  {
    versao: '4.6.1',
    data: '2026-12-25',
    itens: [
      { caminho: '/clientes/relacionamento', texto: 'Aniversariantes, clientes sumidos e perfil de compra, com mensagem pronta para o WhatsApp.' },
      { caminho: '/clientes/grupos', texto: 'Grupos de clientes, com limite a prazo em comum.' },
      { caminho: '/clientes', texto: 'Data de nascimento e preferências do cliente, que aparecem no pedido de venda.' },
      { caminho: '/relatorios/montador', texto: 'Montador de relatórios: colunas, filtros e agrupamentos.' },
      { caminho: '/exportar-dados', texto: 'Exportar todos os dados da empresa em planilhas.' },
      { texto: 'Botão "Colunas" nas listas principais, para escolher colunas, ordem e largura.' },
      { texto: 'Busca no menu: digite o nome da tela.' },
    ],
  },
  {
    versao: '4.6',
    data: '2026-12-25',
    itens: [
      { caminho: '/liberacoes', texto: 'Central de liberações: pedidos, alertas do dia e regras de bloqueio.' },
      { caminho: '/vendas/nova', texto: 'Pedido de venda abaixo do custo e cliente com conta vencida podem pedir motivo ou liberação.' },
      { caminho: '/liberacoes', texto: 'Limites por funcionário para cancelamentos, descontos e sangrias.' },
      { caminho: '/auditoria', texto: 'A Auditoria mostra quem abriu o cadastro ou a ficha de um cliente.' },
      { caminho: '/funcionarios', texto: 'Perfis de acesso prontos, e os da própria loja, para marcar as telas de uma vez.' },
      { texto: 'Ajuda ao lado em cada tela, com passo a passo, campos e busca.' },
    ],
  },
  {
    versao: '4.5',
    data: '2026-12-25',
    itens: [
      { caminho: '/fechamento', texto: 'Fechamento do mês: trava vendas, contas e caixa do período. Só o administrador reabre, com senha e motivo.' },
      { caminho: '/producao', texto: 'Produção: receita com perda e outros custos, baixa da matéria-prima e custo do produto final.' },
      { caminho: '/produtos', texto: 'Unidades de compra no cadastro do produto, como caixa com 12.' },
      { caminho: '/entradas', texto: 'A entrada converte a unidade da nota e avisa quando o custo sobe, com preço sugerido.' },
      { caminho: '/pedidos-compra', texto: 'O pedido de compra pode ser feito na unidade do fornecedor.' },
      { caminho: '/saude', texto: 'Saúde do sistema: banco, disco, backup e integrações em verde, amarelo ou vermelho.' },
      { caminho: '/atualizacao', texto: 'Atualizar o sistema por dentro dele, com backup e volta à versão anterior se falhar.' },
      { texto: 'Esta página, "O que mudou".' },
    ],
  },
  {
    versao: '4.4',
    data: '2026-12-25',
    itens: [
      { caminho: '/api-storebase', texto: 'API de consulta por chave, para outros programas.' },
      { caminho: '/planilhas', texto: 'Envio das vendas e do estoque para o Google Planilhas.' },
      { caminho: '/cobrancas-stripe', texto: 'Cobrança por link ou QR Code pelo Stripe, só em modo de teste.' },
      { caminho: '/backup', texto: 'Teste de restauração do backup.' },
    ],
  },
  {
    versao: '4.3',
    data: '2026-12-25',
    itens: [
      { caminho: '/clientes', texto: 'Busca por CEP e CNPJ, mapa e rota no Google Maps.' },
      { caminho: '/contatos', texto: 'Contatos para o celular.' },
      { caminho: '/pacote-contador', texto: 'Pacote do mês para o contador.' },
      { caminho: '/configuracoes', texto: 'Telegram, cópia do backup no Google Drive e feriados.' },
    ],
  },
  {
    versao: '4.2',
    data: '2026-12-24',
    itens: [
      { caminho: '/notas', texto: 'Central de notas, com NF-e simulada e DIFAL.' },
      { caminho: '/devolucoes-fornecedor', texto: 'Devolução a fornecedor a partir da entrada.' },
    ],
  },
  {
    versao: '4.1',
    data: '2026-12-24',
    itens: [{ caminho: '/quadro', texto: 'Quadro de tarefas, ligado ao Notion e ao Google Agenda.' }],
  },
  {
    versao: '4.0',
    data: '2026-12-24',
    itens: [{ texto: 'Menu Utilitários e revisão das telas.' }],
  },
]

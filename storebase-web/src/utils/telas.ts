import type { Cargo, CodigoTela } from '../types'

/** Telas na ordem do formulário, em grupos. Nova venda acompanha Vendas. */
export const GRUPOS_TELAS: { titulo: string; telas: [CodigoTela, string][] }[] = [
  {
    titulo: 'Loja',
    telas: [
      ['VENDAS', 'Vendas'],
      ['PDV', 'PDV (frente de caixa)'],
      ['VENDAS_ESPERA', 'Vendas não finalizadas (com Vendas ou PDV)'],
      ['ORCAMENTOS', 'Orçamentos'],
      ['SEGUNDA_TELA', 'Abrir a tela do cliente (segundo monitor)'],
      ['VENDAS_REPETIDAS', 'Vendas que se repetem'],
      ['RETIRADAS', 'Retiradas em partes'],
      ['HISTORICO_PRECO_CLIENTE', 'Ver quanto o cliente já pagou'],
      ['ETIQUETAS_ENVIO', 'Etiquetas de envio'],
      ['IMPRESSAO_LOTE', 'Impressão em lote'],
      ['SIMULADOR_PARCELAMENTO', 'Simulador de parcelamento'],
      ['LUCRO_NA_HORA', 'Ver o lucro durante o pedido de venda'],
      ['ORDENS_SERVICO', 'Ordens de serviço'],
      ['SERVICOS', 'Tabela de serviços'],
      ['MODELOS_ORDEM', 'Modelos de ordem de serviço'],
      ['ITENS_CLIENTE', 'Itens do cliente'],
      ['AGENDA_TECNICO', 'Agenda por profissional'],
      ['COMISSOES', 'Comissões'],
      ['DEVOLUCOES', 'Devolução de pedido de venda'],
      ['MOTIVOS_DEVOLUCAO', 'Motivos de devolução'],
      ['NOTAS_FISCAIS', 'NF-e, NFC-e e central de notas'],
      ['NFSE', 'NFS-e'],
      ['DEVOLUCAO_FORNECEDOR', 'Devolução a fornecedor'],
      ['CAIXA', 'Caixa'],
      ['CLIENTES', 'Clientes'],
      ['ANALISE_CLIENTES', 'Análise do cadastro de clientes'],
      ['RELACIONAMENTO', 'Aniversariantes, sumidos e perfil de compra'],
      ['GRUPOS_CLIENTES', 'Grupos de clientes (limite em comum)'],
      ['INDICACOES', 'Indicação de clientes'],
      ['MAPA_CLIENTES', 'Mapa de clientes'],
      ['LUCRO_CLIENTE', 'Lucro por cliente'],
      ['FORNECEDORES', 'Fornecedores'],
      ['NOTA_FORNECEDORES', 'Nota dos fornecedores'],
    ],
  },
  {
    titulo: 'Fiscal',
    telas: [
      ['APURACAO', 'Apuração do mês'],
      ['SPED', 'SPED simulado'],
      ['RETENCOES', 'Retenções de serviço'],
      ['NOVIDADES_FISCAIS', 'Novidades fiscais'],
      ['SIMULADOR_REGIME', 'Simulador de regime'],
      ['SIMULADOR_REFORMA', 'Simulador da reforma'],
      ['PRECO_UF', 'Preço por estado'],
      ['CONSULTA_TRIBUTARIA', 'Consulta tributária'],
      ['BENEFICIOS_FISCAIS', 'Benefícios fiscais'],
      ['AUDITORIA_FISCAL', 'Auditoria fiscal'],
      ['IMPORTACAO_FISCAL', 'Importar tabelas fiscais'],
      ['DIFAL_COMPRAS', 'DIFAL das compras'],
    ],
  },
  {
    titulo: 'Pagar/Receber',
    telas: [
      ['CALENDARIO_FINANCEIRO', 'Calendário financeiro'],
      ['CONTAS_RECEBER', 'Baixa a receber'],
      ['DEBITO_CLIENTE', 'Lançamento de débito'],
      ['CONTAS_PAGAR', 'Baixa a pagar'],
      ['ADIANTAMENTOS', 'Adiantamentos de clientes e a fornecedores'],
      ['FATURAS', 'Faturas'],
      ['DESPESAS_FIXAS', 'Despesas fixas'],
      ['PLANO_CONTAS', 'Plano de contas'],
      ['CONTAS_BANCARIAS', 'Contas bancárias e saldos'],
      ['CONCILIACAO', 'Conciliação bancária'],
      ['MAQUININHAS', 'Maquininhas e valores a receber'],
      ['CARTAO_EMPRESA', 'Cartão de crédito da empresa'],
      ['BOLETOS', 'Boletos simulados'],
      ['CNAB', 'Remessa e retorno (CNAB simulado)'],
      ['CENTROS_CUSTO', 'Gastos por veículo, obra ou setor'],
      ['FECHAMENTO', 'Fechamento do mês (só fechar; reabrir é do administrador)'],
    ],
  },
  {
    titulo: 'Produtos e estoque',
    telas: [
      ['CALCULADORA_PRECO', 'Calculadora de preço'],
      ['PRODUTOS', 'Produtos'],
      ['CATEGORIAS', 'Categorias'],
      ['ETIQUETAS', 'Etiquetas'],
      ['KITS', 'Kits e combos'],
      ['LEVE_JUNTO', 'Sugestões "leve junto"'],
      ['IMPORTACAO_PRODUTOS', 'Importar produtos'],
      ['REAJUSTE_PRECOS', 'Reajuste de preços'],
      ['ESTOQUE', 'Estoque'],
      ['ENTRADAS', 'Entrada por nota'],
      ['INVENTARIO', 'Inventário'],
      ['PERDAS', 'Perdas e quebras'],
      ['PEDIDOS_COMPRA', 'Pedidos de compra'],
      ['PREVISAO_FALTA', 'Previsão de falta'],
      ['PRODUCAO', 'Produção'],
      ['TRANSFERENCIAS', 'Transferência entre empresas'],
    ],
  },
  {
    titulo: 'Relatórios',
    telas: [
      ['DRE', 'DRE (resultado)'],
      ['RELATORIO_VENDAS', 'Vendas e serviços'],
      ['RELATORIO_FATURAMENTO', 'Faturamento'],
      ['RELATORIO_CLIENTES', 'Clientes'],
      ['RELATORIO_ESTOQUE', 'Estoque'],
      ['RELATORIO_MOVIMENTACAO', 'Movimentação do estoque'],
      ['RELATORIO_KARDEX', 'Kardex do produto'],
      ['RELATORIO_PRODUTOS', 'Produtos vendidos'],
      ['RELATORIO_MAIS_VENDIDOS', 'Mais vendidos'],
      ['RELATORIO_CURVA_ABC', 'Curva ABC'],
      ['RELATORIO_HORARIOS', 'Mapa de horários'],
      ['RELATORIO_RETROSPECTIVA', 'Retrospectiva do ano'],
      ['RELATORIO_CAIXA', 'Caixa'],
      ['RELATORIO_COMPARATIVO', 'Comparativo de empresas'],
      ['RELATORIO_VENDAS_PERDIDAS', 'Vendas perdidas'],
      ['RELATORIO_MONTADOR', 'Montador de relatórios'],
      ['EXPECTATIVAS', 'Expectativas da economia'],
    ],
  },
  {
    titulo: 'Administração',
    telas: [
      ['METAS', 'Metas de venda'],
      ['PERSONALIZACAO', 'Personalizar comprovante, orçamento e ordem'],
      ['MATRIZ_TRIBUTARIA', 'Matriz tributária'],
      ['EMPRESAS', 'Empresas'],
      ['CONFIGURACOES', 'Configurações'],
      ['ATALHOS', 'Central de atalhos'],
      ['AUDITORIA', 'Auditoria'],
      ['AGENDA', 'Agenda'],
      ['LIBERACOES', 'Central de liberações'],
      ['QUADRO', 'Quadro de tarefas'],
      ['CHAT', 'Chat entre funcionários'],
      ['LIXEIRA', 'Lixeira'],
      ['EXPORTAR_CONTATOS', 'Exportar contatos para o celular'],
      ['PACOTE_CONTADOR', 'Pacote para o contador'],
      ['API', 'API do StoreBase (chaves)'],
      ['PLANILHAS', 'Google Planilhas'],
      ['COBRANCAS_STRIPE', 'Cobranças Stripe (teste)'],
      ['SAUDE', 'Saúde do sistema'],
      ['PAINEL_TV', 'Painel de TV'],
      ['EXPORTAR_DADOS', 'Exportar a empresa em planilhas'],
    ],
  },
  {
    titulo: 'Avisos e automação',
    telas: [
      ['AVISOS', 'Central de avisos'],
      ['AUTOMACOES', 'Automações'],
      ['MARCOS', 'Marcos do negócio'],
      ['DATAS_COMERCIAIS', 'Datas comerciais'],
      ['CONTAS_CONSUMO', 'Contas de consumo'],
    ],
  },
  { titulo: 'Gráfica e personalizados', telas: [['GRAFICA_PEDIDOS', 'Pedidos gráficos (com Orçamentos)'], ['GRAFICA_PRODUCAO', 'Fila de produção gráfica']] },
  { titulo: 'Material de construção', telas: [['CONSTRUCAO_MATERIAIS', 'Materiais e medidas (com Produtos)'], ['CONSTRUCAO_OBRAS', 'Obras e estimativas (com Orçamentos)']] },
  { titulo: 'Academia', telas: [['ACADEMIA_ALUNOS', 'Alunos e frequência (com Assinaturas)'], ['ACADEMIA_AULAS', 'Aulas coletivas (com Assinaturas)']] },
  { titulo: 'Salão, barbearia e estética', telas: [['SALAO_AGENDA', 'Agenda de beleza (com Ordens de serviço)'], ['SALAO_HISTORICO', 'Histórico e retornos (com Ordens de serviço)']] },
  { titulo: 'Padaria e confeitaria', telas: [['PADARIA_PRODUCAO', 'Fornadas e validades (com Produção)'], ['ENCOMENDAS_PADARIA', 'Encomendas (com Orçamentos)']] },
  { titulo: 'Restaurante e lanchonete', telas: [['RESTAURANTE', 'Mesas, comandas e cardápio'], ['COZINHA_RESTAURANTE', 'Fila de preparo']] },
  { titulo: 'Assistência técnica', telas: [['ASSISTENCIA', 'Equipamentos e atendimentos']] },
  { titulo: 'Oficina mecânica', telas: [['OFICINA', 'Veículos e atendimentos']] },
  { titulo: 'Aluguéis', telas: [['ALUGUEIS', 'Itens, reservas e locações']] },
  { titulo: 'Frota', telas: [['VEICULOS', 'Veículos'], ['MOTORISTAS', 'Motoristas'], ['ABASTECIMENTOS', 'Abastecimentos'], ['MANUTENCOES_FROTA', 'Manutenções'], ['VENCIMENTOS_FROTA', 'Vencimentos'], ['SAIDAS_FROTA', 'Saídas e retornos'], ['CUSTOS_FROTA', 'Custo por veículo'], ['MAPA_FROTA', 'Mapa e ANP'], ['ENTREGAS_FROTA', 'Entregas'], ['RASTREAMENTO_FROTA', 'Rastreamento'], ['RESERVAS_FROTA', 'Reservas de veículos'], ['MULTAS_FROTA', 'Multas'], ['PNEUS_FROTA', 'Pneus']] },
  {
    titulo: 'Assinaturas',
    telas: [
      ['PLANOS_ASSINATURA', 'Planos de assinatura'],
      ['ASSINATURAS', 'Assinaturas (adesão, uso, pausa, inadimplência)'],
      ['CAIXA_ASSINATURA', 'Caixa do mês (entregas de produtos)'],
      ['PAINEL_ASSINATURAS', 'Painel de assinaturas'],
    ],
  },
]

/** Ponto de partida no cadastro, igual ao do servidor. O administrador tem sempre todas. */
export const TELAS_SUGERIDAS: Record<Cargo, CodigoTela[]> = {
  ADMINISTRADOR: GRUPOS_TELAS.flatMap(({ telas }) => telas.map(([codigo]) => codigo)),
  VENDEDOR: ['VENDAS', 'PDV', 'VENDAS_ESPERA', 'ORCAMENTOS', 'ORDENS_SERVICO', 'DEVOLUCOES', 'CAIXA', 'CLIENTES',
    'SEGUNDA_TELA', 'RETIRADAS', 'ETIQUETAS_ENVIO', 'IMPRESSAO_LOTE'],
  GERENTE_ESTOQUE: [
    'PRODUTOS',
    'CATEGORIAS',
    'ETIQUETAS',
    'KITS',
    'IMPORTACAO_PRODUTOS',
    'INVENTARIO',
    'PERDAS',
    'ESTOQUE',
    'ENTRADAS',
    'FORNECEDORES',
    'PEDIDOS_COMPRA',
    'PREVISAO_FALTA',
    'TRANSFERENCIAS',
    'RELATORIO_MOVIMENTACAO',
    'RELATORIO_KARDEX',
  ],
}

/** Nome da tela fora do formulário, onde o grupo não aparece. */
export function nomeTela(codigo: string): string {
  for (const { titulo, telas } of GRUPOS_TELAS) {
    const tela = telas.find(([outro]) => outro === codigo)
    if (tela) return titulo === 'Relatórios' ? `Relatório: ${tela[1]}` : tela[1]
  }
  return codigo
}

const dosGrupos = (...titulos: string[]): CodigoTela[] =>
  GRUPOS_TELAS.filter(({ titulo }) => titulos.includes(titulo)).flatMap(({ telas }) => telas.map(([codigo]) => codigo))

/** Perfis que vêm com o sistema. Só preenchem as telas: o acesso continua sendo de cada funcionário. */
export const PERFIS_PRONTOS: { nome: string; telas: CodigoTela[] }[] = [
  { nome: 'Caixa', telas: ['VENDAS', 'PDV', 'VENDAS_ESPERA', 'CAIXA', 'CLIENTES'] },
  { nome: 'Vendedor', telas: TELAS_SUGERIDAS.VENDEDOR },
  { nome: 'Estoquista', telas: TELAS_SUGERIDAS.GERENTE_ESTOQUE },
  {
    nome: 'Financeiro',
    telas: [...dosGrupos('Pagar/Receber'), 'CLIENTES', 'DRE', 'RELATORIO_FATURAMENTO', 'RELATORIO_CAIXA'],
  },
  {
    nome: 'Gerente',
    telas: [
      ...dosGrupos('Loja', 'Pagar/Receber', 'Produtos e estoque', 'Relatórios'),
      'METAS',
      'AGENDA',
      'QUADRO',
      'CHAT',
      'AUDITORIA',
      'LIBERACOES',
    ],
  },
]

export const nomeDaTela = (codigo: CodigoTela): string =>
  GRUPOS_TELAS.flatMap(({ telas }) => telas).find(([outro]) => outro === codigo)?.[1] ?? codigo

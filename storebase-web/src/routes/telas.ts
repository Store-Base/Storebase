import {
  Boxes,
  BellRing,
  Building2,
  CalendarDays,
  ChartColumn,
  Factory,
  HeartHandshake,
  Plug,
  FileText,
  HandCoins,
  History,
  Landmark,
  type LucideIcon,
  MessageSquare,
  Package,
  ReceiptText,
  Truck,
  Repeat,
  Settings,
  ShoppingCart,
  SquareKanban,
  Target,
  ToolCase,
  UserCheck,
  Users,
  Wallet,
  Wrench,
  ShieldCheck,
  Utensils,
  CookingPot,
  Croissant,
  Cake,
  HardHat,
  Printer,
  Dumbbell,
  Scissors,
} from 'lucide-react'
import type { CodigoTela, Modulo, Sessao } from '../types'
import type { RecursosVenda } from '../types/recursos'

export interface Tela {
  /** Só existe como endereço: não aparece no menu nem na busca. */
  oculta?: boolean
  caminho: string
  titulo: string
  /** O que o administrador libera em Funcionários. Sem código, a tela é de todos. */
  codigo?: CodigoTela
  soAdministrador?: boolean
  /** Além do próprio código, o servidor pede uma destas. */
  exigeUma?: CodigoTela[]
  /** Só existe com o regime de caixa ligado em Configurações. */
  regimeCaixa?: boolean
  /** Só aparece com a transferência entre empresas ligada em Configurações. */
  transferencia?: boolean
  /** Só existe com a função ligada em Configurações. */
  recurso?: 'telaCliente' | 'vendaRepetida' | 'indicacao' | 'leveJunto'
  /** Só aparece nas empresas com o módulo ligado. Sem módulo, é padrão para todas. */
  modulo?: Modulo
  moduloAdicional?: Modulo
  /** Direto no menu. Sem ícone nem grupo, a tela existe mas não aparece nele. */
  icone?: LucideIcon
  /** Item do menu que abre os caminhos dentro dele. */
  grupo?: GrupoMenu
  /** Nome dentro do grupo. */
  nomeNoGrupo?: string
}

export interface GrupoMenu {
  titulo: string
  icone: LucideIcon
}

const GRAFICA: GrupoMenu = { titulo: 'Gráfica e personalizados', icone: Printer }
const CONSTRUCAO: GrupoMenu = { titulo: 'Material de construção', icone: HardHat }
const ACADEMIA: GrupoMenu = { titulo: 'Academia', icone: Dumbbell }
const SALAO: GrupoMenu = { titulo: 'Salão, barbearia e estética', icone: Scissors }
const ORDENS: GrupoMenu = { titulo: 'Ordens de serviço', icone: Wrench }
const FROTA: GrupoMenu = { titulo: 'Frota', icone: Truck }
const ASSINATURAS: GrupoMenu = { titulo: 'Assinaturas', icone: Repeat }
const VENDAS: GrupoMenu = { titulo: 'Vendas', icone: ShoppingCart }
const CLIENTES: GrupoMenu = { titulo: 'Clientes', icone: Users }
const RELACIONAMENTO: GrupoMenu = { titulo: 'Relacionamento', icone: HeartHandshake }
const INTEGRACOES: GrupoMenu = { titulo: 'Integrações', icone: Plug }
const ESTOQUE: GrupoMenu = { titulo: 'Estoque', icone: Boxes }
const PRODUTOS: GrupoMenu = { titulo: 'Produtos', icone: Package }
const FINANCEIRO: GrupoMenu = { titulo: 'Pagar/Receber', icone: HandCoins }
const FISCAL: GrupoMenu = { titulo: 'Fiscal', icone: ReceiptText }
const BANCOS: GrupoMenu = { titulo: 'Bancos e cartões', icone: Landmark }
const RELATORIOS: GrupoMenu = { titulo: 'Relatórios', icone: ChartColumn }
const AVISOS: GrupoMenu = { titulo: 'Avisos e automação', icone: BellRing }
const UTILITARIOS: GrupoMenu = { titulo: 'Utilitários', icone: ToolCase }

/**
 * Fonte única das rotas e do menu. O administrador escolhe as telas de cada funcionário;
 * quem garante o acesso é sempre o servidor.
 */
export const TELAS: Tela[] = [
  // Fora do menu: o nome StoreBase, no alto, volta para ele.
  {
    caminho: '/dashboard',
    titulo: 'Dashboard',
  },
  {
    caminho: '/produtos',
    titulo: 'Produtos',
    codigo: 'PRODUTOS',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Produto',
  },
  {
    caminho: '/produtos/repetidos',
    titulo: 'Produtos repetidos',
    codigo: 'PRODUTOS',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Repetidos',
  },
  {
    caminho: '/categorias',
    titulo: 'Categorias',
    codigo: 'CATEGORIAS',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Categoria',
  },
  {
    caminho: '/kits',
    titulo: 'Kits e combos',
    codigo: 'KITS',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Kits',
  },
  {
    caminho: '/produtos/leve-junto',
    titulo: 'Leve junto',
    codigo: 'LEVE_JUNTO',
    recurso: 'leveJunto',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Leve junto',
  },
  {
    caminho: '/reajuste-precos',
    titulo: 'Reajuste de preços',
    codigo: 'REAJUSTE_PRECOS',
    grupo: PRODUTOS,
    nomeNoGrupo: 'Reajuste',
  },
  {
    caminho: '/clientes',
    titulo: 'Clientes',
    codigo: 'CLIENTES',
    grupo: CLIENTES,
  },
  // Fora do menu: abre pela lista de clientes, pela busca geral e pela análise.
  {
    caminho: '/clientes/ficha',
    titulo: 'Ficha do cliente',
    codigo: 'CLIENTES',
  },
  {
    caminho: '/clientes/relacionamento',
    titulo: 'Aniversariantes, sumidos e perfil',
    codigo: 'RELACIONAMENTO',
    grupo: RELACIONAMENTO,
    nomeNoGrupo: 'Aniversários e perfil',
    modulo: 'RELACIONAMENTO',
  },
  {
    caminho: '/clientes/grupos',
    titulo: 'Grupos de clientes',
    codigo: 'GRUPOS_CLIENTES',
    grupo: RELACIONAMENTO,
    nomeNoGrupo: 'Grupos',
    modulo: 'RELACIONAMENTO',
  },
  {
    caminho: '/clientes/indicacoes',
    titulo: 'Indicação de clientes',
    codigo: 'INDICACOES',
    recurso: 'indicacao',
    grupo: RELACIONAMENTO,
    nomeNoGrupo: 'Indicações',
    modulo: 'RELACIONAMENTO',
  },
  {
    caminho: '/clientes/mapa',
    titulo: 'Mapa de clientes',
    codigo: 'MAPA_CLIENTES',
    grupo: RELACIONAMENTO,
    nomeNoGrupo: 'Mapa',
    modulo: 'RELACIONAMENTO',
  },
  {
    caminho: '/clientes/lucro',
    titulo: 'Lucro por cliente',
    codigo: 'LUCRO_CLIENTE',
    grupo: RELACIONAMENTO,
    modulo: 'RELACIONAMENTO',
  },
  {
    caminho: '/fornecedores',
    titulo: 'Fornecedores',
    codigo: 'FORNECEDORES',
    grupo: CLIENTES,
  },
  {
    caminho: '/notas-fornecedor',
    titulo: 'Nota dos fornecedores',
    codigo: 'NOTA_FORNECEDORES',
    grupo: CLIENTES,
  },
  {
    caminho: '/funcionarios',
    titulo: 'Funcionários',
    soAdministrador: true,
    icone: UserCheck,
  },
  {
    caminho: '/agenda',
    titulo: 'Agenda',
    codigo: 'AGENDA',
    icone: CalendarDays,
  },
  {
    caminho: '/quadro',
    titulo: 'Quadro de tarefas',
    codigo: 'QUADRO',
    icone: SquareKanban,
  },
  // Fora do menu: a volta da entrada no Google.
  {
    caminho: '/quadro/google',
    titulo: 'Ligar o Google Agenda',
    codigo: 'QUADRO',
    oculta: true,
  },
  {
    caminho: '/chat',
    titulo: 'Chat',
    codigo: 'CHAT',
    icone: MessageSquare,
  },
  {
    caminho: '/orcamentos',
    titulo: 'Orçamentos',
    codigo: 'ORCAMENTOS',
    icone: FileText,
  },
  {
    caminho: '/ordens-servico',
    titulo: 'Ordens de serviço',
    codigo: 'ORDENS_SERVICO',
    grupo: ORDENS,
    nomeNoGrupo: 'Ordens',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/agenda-tecnico',
    titulo: 'Agenda por profissional',
    codigo: 'AGENDA_TECNICO',
    grupo: ORDENS,
    nomeNoGrupo: 'Agenda por profissional',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/comissoes',
    titulo: 'Comissões',
    codigo: 'COMISSOES',
    grupo: ORDENS,
    nomeNoGrupo: 'Comissões',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/modelos-ordem',
    titulo: 'Modelos de ordem',
    codigo: 'MODELOS_ORDEM',
    grupo: ORDENS,
    nomeNoGrupo: 'Modelos',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/itens-cliente',
    titulo: 'Itens do cliente',
    codigo: 'ITENS_CLIENTE',
    grupo: ORDENS,
    nomeNoGrupo: 'Itens do cliente',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/servicos',
    titulo: 'Serviços',
    codigo: 'SERVICOS',
    grupo: ORDENS,
    nomeNoGrupo: 'Serviços',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/vendas',
    titulo: 'Vendas',
    codigo: 'VENDAS',
    grupo: VENDAS,
    nomeNoGrupo: 'Pedido de venda',
  },
  {
    caminho: '/vendas/nao-finalizadas',
    titulo: 'Vendas não finalizadas',
    codigo: 'VENDAS_ESPERA',
    exigeUma: ['VENDAS', 'PDV'],
    grupo: VENDAS,
    nomeNoGrupo: 'Não finalizadas',
  },
  {
    caminho: '/vendas/repetidas',
    titulo: 'Vendas que se repetem',
    codigo: 'VENDAS_REPETIDAS',
    recurso: 'vendaRepetida',
    grupo: VENDAS,
    nomeNoGrupo: 'Que se repetem',
  },
  {
    caminho: '/vendas/retiradas',
    titulo: 'Retiradas pendentes',
    codigo: 'RETIRADAS',
    grupo: VENDAS,
    nomeNoGrupo: 'Retiradas',
  },
  {
    caminho: '/vendas/etiquetas-envio',
    titulo: 'Etiquetas de envio',
    codigo: 'ETIQUETAS_ENVIO',
    grupo: VENDAS,
    nomeNoGrupo: 'Etiquetas de envio',
  },
  // Fora do menu: a segunda tela abre pelo botão do pedido de venda e do PDV.
  {
    caminho: '/tela-cliente',
    titulo: 'Tela do cliente',
    codigo: 'SEGUNDA_TELA',
    recurso: 'telaCliente',
    oculta: true,
  },
  {
    caminho: '/devolucoes',
    titulo: 'Devolução de pedido de venda',
    codigo: 'DEVOLUCOES',
    grupo: VENDAS,
  },
  {
    caminho: '/devolucoes/motivos',
    titulo: 'Motivos de devolução',
    codigo: 'MOTIVOS_DEVOLUCAO',
    grupo: VENDAS,
  },
  {
    caminho: '/notas/nfe',
    titulo: 'NF-e',
    codigo: 'NOTAS_FISCAIS',
    grupo: VENDAS,
  },
  {
    caminho: '/notas/nfce',
    titulo: 'NFC-e',
    codigo: 'NOTAS_FISCAIS',
    grupo: VENDAS,
  },
  {
    caminho: '/notas/nfse',
    titulo: 'NFS-e',
    codigo: 'NFSE',
    grupo: VENDAS,
    modulo: 'SERVICOS',
  },
  {
    caminho: '/notas',
    titulo: 'Central de notas',
    codigo: 'NOTAS_FISCAIS',
    grupo: VENDAS,
    nomeNoGrupo: 'Todas as notas',
  },
  {
    caminho: '/vendas/nova',
    titulo: 'Novo pedido de venda',
    codigo: 'VENDAS',
  },
  {
    caminho: '/pdv',
    titulo: 'PDV',
    codigo: 'PDV',
    grupo: VENDAS,
    nomeNoGrupo: 'PDV (tela cheia)',
  },
  {
    caminho: '/caixa',
    titulo: 'Caixa',
    codigo: 'CAIXA',
    regimeCaixa: true,
    icone: Wallet,
  },
  {
    caminho: '/receber',
    titulo: 'Baixa a receber',
    codigo: 'CONTAS_RECEBER',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/debitos',
    titulo: 'Lançamento de débito',
    codigo: 'DEBITO_CLIENTE',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/pagar',
    titulo: 'Baixa a pagar',
    codigo: 'CONTAS_PAGAR',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/adiantamentos',
    titulo: 'Adiantamentos',
    codigo: 'ADIANTAMENTOS',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/calendario-financeiro',
    titulo: 'Calendário financeiro',
    codigo: 'CALENDARIO_FINANCEIRO',
    grupo: FINANCEIRO,
    nomeNoGrupo: 'Calendário',
  },
  {
    caminho: '/boletos',
    titulo: 'Boletos',
    codigo: 'BOLETOS',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/cnab',
    titulo: 'Remessa e retorno',
    codigo: 'CNAB',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/centros-custo',
    titulo: 'Gastos por centro',
    codigo: 'CENTROS_CUSTO',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/faturas',
    titulo: 'Faturas',
    codigo: 'FATURAS',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/contas-bancarias',
    titulo: 'Contas bancárias',
    codigo: 'CONTAS_BANCARIAS',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/conciliacao',
    titulo: 'Conciliação bancária',
    codigo: 'CONCILIACAO',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/maquininhas',
    titulo: 'Maquininhas',
    codigo: 'MAQUININHAS',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/cartao-empresa',
    titulo: 'Cartão da empresa',
    codigo: 'CARTAO_EMPRESA',
    grupo: BANCOS,
    modulo: 'BANCOS',
  },
  {
    caminho: '/despesas-fixas',
    titulo: 'Despesas fixas',
    codigo: 'DESPESAS_FIXAS',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/fechamento',
    titulo: 'Fechamento do mês',
    codigo: 'FECHAMENTO',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/plano-contas',
    titulo: 'Plano de contas',
    codigo: 'PLANO_CONTAS',
    grupo: FINANCEIRO,
  },
  {
    caminho: '/fiscal/apuracao',
    titulo: 'Apuração do mês',
    codigo: 'APURACAO',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/sped',
    titulo: 'SPED simulado',
    codigo: 'SPED',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/retencoes',
    titulo: 'Retenções de serviço',
    codigo: 'RETENCOES',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/novidades',
    titulo: 'Novidades fiscais',
    codigo: 'NOVIDADES_FISCAIS',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/simulador-regime',
    titulo: 'Simulador de regime',
    codigo: 'SIMULADOR_REGIME',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/simulador-reforma',
    titulo: 'Simulador da reforma',
    codigo: 'SIMULADOR_REFORMA',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/preco-uf',
    titulo: 'Preço por estado',
    codigo: 'PRECO_UF',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/consulta',
    titulo: 'Consulta tributária',
    codigo: 'CONSULTA_TRIBUTARIA',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/beneficios',
    titulo: 'Benefícios fiscais',
    codigo: 'BENEFICIOS_FISCAIS',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/auditoria',
    titulo: 'Auditoria fiscal',
    codigo: 'AUDITORIA_FISCAL',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/importar',
    titulo: 'Importar tabelas fiscais',
    codigo: 'IMPORTACAO_FISCAL',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/fiscal/difal-compras',
    titulo: 'DIFAL das compras',
    codigo: 'DIFAL_COMPRAS',
    grupo: FISCAL,
    modulo: 'FISCAL',
  },
  {
    caminho: '/estoque',
    titulo: 'Estoque',
    codigo: 'ESTOQUE',
    grupo: ESTOQUE,
  },
  {
    caminho: '/entradas',
    titulo: 'Entrada por nota',
    codigo: 'ENTRADAS',
    grupo: ESTOQUE,
    nomeNoGrupo: 'Entrada',
  },
  {
    caminho: '/devolucoes-fornecedor',
    titulo: 'Devolução a fornecedor',
    codigo: 'DEVOLUCAO_FORNECEDOR',
    grupo: ESTOQUE,
    nomeNoGrupo: 'Devolução a fornecedor',
  },
  {
    caminho: '/inventario',
    titulo: 'Inventário',
    codigo: 'INVENTARIO',
    grupo: ESTOQUE,
  },
  {
    caminho: '/perdas',
    titulo: 'Perdas e quebras',
    codigo: 'PERDAS',
    grupo: ESTOQUE,
  },
  {
    caminho: '/producao',
    titulo: 'Produção',
    codigo: 'PRODUCAO',
    icone: Factory,
    modulo: 'PRODUCAO',
  },
  {
    caminho: '/pedidos-compra',
    titulo: 'Pedidos de compra',
    codigo: 'PEDIDOS_COMPRA',
    grupo: ESTOQUE,
  },
  {
    caminho: '/previsao-falta',
    titulo: 'Previsão de falta',
    codigo: 'PREVISAO_FALTA',
    grupo: ESTOQUE,
  },
  {
    caminho: '/transferencias',
    titulo: 'Transferência entre empresas',
    codigo: 'TRANSFERENCIAS',
    transferencia: true,
    grupo: ESTOQUE,
    nomeNoGrupo: 'Transferência',
  },
  {
    caminho: '/dre',
    titulo: 'DRE (resultado)',
    codigo: 'DRE',
    grupo: RELATORIOS,
    nomeNoGrupo: 'DRE',
  },
  {
    caminho: '/relatorios/vendas',
    titulo: 'Relatório de vendas',
    codigo: 'RELATORIO_VENDAS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Vendas',
  },
  {
    caminho: '/relatorios/servicos',
    titulo: 'Relatório de serviços',
    codigo: 'RELATORIO_VENDAS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Serviços',
    modulo: 'SERVICOS',
  },
  {
    caminho: '/relatorios/faturamento',
    titulo: 'Relatório de faturamento',
    codigo: 'RELATORIO_FATURAMENTO',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Faturamento',
  },
  {
    caminho: '/relatorios/clientes',
    titulo: 'Relatório de clientes',
    codigo: 'RELATORIO_CLIENTES',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Clientes',
  },
  {
    caminho: '/relatorios/estoque',
    titulo: 'Relatório de estoque',
    codigo: 'RELATORIO_ESTOQUE',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Estoque',
  },
  {
    caminho: '/relatorios/movimentacao-estoque',
    titulo: 'Movimentação do estoque',
    codigo: 'RELATORIO_MOVIMENTACAO',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Movimentação',
  },
  {
    caminho: '/relatorios/kardex',
    titulo: 'Kardex do produto',
    codigo: 'RELATORIO_KARDEX',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Kardex',
  },
  {
    caminho: '/relatorios/produtos',
    titulo: 'Relatório de produtos vendidos',
    codigo: 'RELATORIO_PRODUTOS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Produtos',
  },
  {
    caminho: '/relatorios/mais-vendidos',
    titulo: 'Relatório dos mais vendidos',
    codigo: 'RELATORIO_MAIS_VENDIDOS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Mais vendidos',
  },
  {
    caminho: '/relatorios/curva-abc',
    titulo: 'Curva ABC de produtos',
    codigo: 'RELATORIO_CURVA_ABC',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Curva ABC',
  },
  {
    caminho: '/relatorios/caixa',
    titulo: 'Relatório de caixa',
    codigo: 'RELATORIO_CAIXA',
    regimeCaixa: true,
    grupo: RELATORIOS,
    nomeNoGrupo: 'Caixa',
  },
  {
    caminho: '/relatorios/comparativo',
    titulo: 'Comparativo de empresas',
    codigo: 'RELATORIO_COMPARATIVO',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Comparativo',
  },
  {
    caminho: '/relatorios/vendas-perdidas',
    titulo: 'Vendas perdidas',
    codigo: 'RELATORIO_VENDAS_PERDIDAS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Vendas perdidas',
  },
  {
    caminho: '/relatorios/horarios',
    titulo: 'Mapa de horários',
    codigo: 'RELATORIO_HORARIOS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Horários',
  },
  {
    caminho: '/relatorios/retrospectiva',
    titulo: 'Retrospectiva do ano',
    codigo: 'RELATORIO_RETROSPECTIVA',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Retrospectiva',
  },
  {
    caminho: '/relatorios/montador',
    titulo: 'Montador de relatórios',
    codigo: 'RELATORIO_MONTADOR',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Montador',
  },
  {
    caminho: '/expectativas',
    titulo: 'Expectativas da economia',
    codigo: 'EXPECTATIVAS',
    grupo: RELATORIOS,
    nomeNoGrupo: 'Expectativas',
  },
  {
    caminho: '/metas',
    titulo: 'Metas de venda',
    codigo: 'METAS',
    icone: Target,
  },
  {
    caminho: '/matriz-tributaria',
    titulo: 'Matriz tributária',
    codigo: 'MATRIZ_TRIBUTARIA',
    icone: Landmark,
  },
  {
    caminho: '/empresas',
    titulo: 'Empresas',
    codigo: 'EMPRESAS',
    icone: Building2,
  },
  { caminho: '/avisos', titulo: 'Central de avisos', codigo: 'AVISOS', grupo: AVISOS, modulo: 'AVISOS' },
  { caminho: '/automacoes', titulo: 'Automações', codigo: 'AUTOMACOES', grupo: AVISOS, modulo: 'AVISOS' },
  { caminho: '/marcos', titulo: 'Marcos do negócio', codigo: 'MARCOS', grupo: AVISOS, modulo: 'AVISOS' },
  { caminho: '/datas-comerciais', titulo: 'Datas comerciais', codigo: 'DATAS_COMERCIAIS', grupo: AVISOS, modulo: 'AVISOS' },
  { caminho: '/consumo', titulo: 'Contas de consumo', codigo: 'CONTAS_CONSUMO', grupo: FINANCEIRO },
  {
    caminho: '/calculadora-preco',
    titulo: 'Calculadora de preço',
    codigo: 'CALCULADORA_PRECO',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/parcelamento',
    titulo: 'Simulador de parcelamento',
    codigo: 'SIMULADOR_PARCELAMENTO',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/etiquetas',
    titulo: 'Etiquetas',
    codigo: 'ETIQUETAS',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/importar-produtos',
    titulo: 'Importar produtos',
    codigo: 'IMPORTACAO_PRODUTOS',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/clientes/analise',
    titulo: 'Análise do cadastro de clientes',
    codigo: 'ANALISE_CLIENTES',
    grupo: UTILITARIOS,
    nomeNoGrupo: 'Análise do cadastro',
  },
  {
    caminho: '/contatos',
    titulo: 'Contatos para o celular',
    codigo: 'EXPORTAR_CONTATOS',
    grupo: UTILITARIOS,
    nomeNoGrupo: 'Contatos (vCard)',
  },
  {
    caminho: '/pacote-contador',
    titulo: 'Pacote para o contador',
    codigo: 'PACOTE_CONTADOR',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/api-storebase',
    titulo: 'API do StoreBase',
    codigo: 'API',
    grupo: INTEGRACOES,
    modulo: 'INTEGRACOES',
  },
  {
    caminho: '/planilhas',
    titulo: 'Google Planilhas',
    codigo: 'PLANILHAS',
    grupo: INTEGRACOES,
    modulo: 'INTEGRACOES',
  },
  // A volta do Google depois de permitir o acesso.
  {
    caminho: '/planilhas/google',
    titulo: 'Google Planilhas',
    codigo: 'PLANILHAS',
    oculta: true,
    modulo: 'INTEGRACOES',
  },
  {
    caminho: '/cobrancas-stripe',
    titulo: 'Cobranças Stripe (teste)',
    codigo: 'COBRANCAS_STRIPE',
    grupo: INTEGRACOES,
    modulo: 'INTEGRACOES',
  },
  {
    caminho: '/frota/veiculos',
    titulo: 'Veículos',
    codigo: 'VEICULOS',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/motoristas',
    titulo: 'Motoristas',
    codigo: 'MOTORISTAS',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/abastecimentos',
    titulo: 'Abastecimentos',
    codigo: 'ABASTECIMENTOS',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/manutencoes',
    titulo: 'Manutenções',
    codigo: 'MANUTENCOES_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/vencimentos',
    titulo: 'Vencimentos',
    codigo: 'VENCIMENTOS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/saidas',
    titulo: 'Saídas e retornos',
    codigo: 'SAIDAS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/custos',
    titulo: 'Custo por veículo',
    codigo: 'CUSTOS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/mapa',
    titulo: 'Mapa e ANP',
    codigo: 'MAPA_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/entregas',
    titulo: 'Entregas',
    codigo: 'ENTREGAS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/rastreamento',
    titulo: 'Rastreamento',
    codigo: 'RASTREAMENTO_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/reservas',
    titulo: 'Reservas de veículos',
    codigo: 'RESERVAS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/multas',
    titulo: 'Multas',
    codigo: 'MULTAS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/frota/pneus',
    titulo: 'Pneus',
    codigo: 'PNEUS_FROTA',
    grupo: FROTA,
    modulo: 'FROTA',
  },
  {
    caminho: '/grafica/pedidos',
    titulo: 'Pedidos gráficos',
    codigo: 'GRAFICA_PEDIDOS',
    grupo: GRAFICA,
    modulo: 'GRAFICA',
    exigeUma: ['ORCAMENTOS'],
  },
  {
    caminho: '/grafica/fila',
    titulo: 'Fila de produção gráfica',
    codigo: 'GRAFICA_PRODUCAO',
    grupo: GRAFICA,
    modulo: 'GRAFICA',
  },
  {
    caminho: '/construcao/materiais',
    titulo: 'Materiais e medidas',
    codigo: 'CONSTRUCAO_MATERIAIS',
    grupo: CONSTRUCAO,
    modulo: 'CONSTRUCAO',
    exigeUma: ['PRODUTOS'],
  },
  {
    caminho: '/construcao/obras',
    titulo: 'Obras e estimativas',
    codigo: 'CONSTRUCAO_OBRAS',
    grupo: CONSTRUCAO,
    modulo: 'CONSTRUCAO',
    exigeUma: ['ORCAMENTOS'],
  },
  {
    caminho: '/academia/alunos',
    titulo: 'Alunos e frequência',
    codigo: 'ACADEMIA_ALUNOS',
    grupo: ACADEMIA,
    modulo: 'ACADEMIA',
    moduloAdicional: 'ASSINATURAS',
    exigeUma: ['ASSINATURAS'],
  },
  {
    caminho: '/academia/aulas',
    titulo: 'Aulas coletivas',
    codigo: 'ACADEMIA_AULAS',
    grupo: ACADEMIA,
    modulo: 'ACADEMIA',
    moduloAdicional: 'ASSINATURAS',
    exigeUma: ['ASSINATURAS'],
  },
  {
    caminho: '/salao/agenda',
    titulo: 'Agenda de beleza',
    codigo: 'SALAO_AGENDA',
    grupo: SALAO,
    modulo: 'SALAO',
    moduloAdicional: 'SERVICOS',
    exigeUma: ['ORDENS_SERVICO'],
  },
  {
    caminho: '/salao/historico',
    titulo: 'Histórico e retornos',
    codigo: 'SALAO_HISTORICO',
    grupo: SALAO,
    modulo: 'SALAO',
    moduloAdicional: 'SERVICOS',
    exigeUma: ['ORDENS_SERVICO'],
  },
  {
    caminho: '/padaria/fornadas',
    titulo: 'Fornadas e validades',
    codigo: 'PADARIA_PRODUCAO',
    modulo: 'PADARIA',
    moduloAdicional: 'PRODUCAO',
    exigeUma: ['PRODUCAO'],
    icone: Croissant,
  },
  {
    caminho: '/padaria/encomendas',
    titulo: 'Encomendas da padaria',
    codigo: 'ENCOMENDAS_PADARIA',
    modulo: 'PADARIA',
    exigeUma: ['ORCAMENTOS'],
    icone: Cake,
  },
  {
    caminho: '/restaurante',
    titulo: 'Restaurante e lanchonete',
    codigo: 'RESTAURANTE',
    modulo: 'RESTAURANTE',
    icone: Utensils,
  },
  {
    caminho: '/restaurante/cozinha',
    titulo: 'Fila de preparo',
    codigo: 'COZINHA_RESTAURANTE',
    modulo: 'RESTAURANTE',
    icone: CookingPot,
  },
  {
    caminho: '/assistencia',
    titulo: 'Assistência técnica',
    codigo: 'ASSISTENCIA',
    modulo: 'ASSISTENCIA',
    moduloAdicional: 'SERVICOS',
    exigeUma: ['ORDENS_SERVICO'],
    icone: Wrench,
  },
  {
    caminho: '/oficina',
    titulo: 'Oficina mecânica',
    codigo: 'OFICINA',
    modulo: 'OFICINA',
    moduloAdicional: 'SERVICOS',
    exigeUma: ['ORDENS_SERVICO'],
    icone: Wrench,
  },
  {
    caminho: '/alugueis',
    titulo: 'Aluguéis',
    codigo: 'ALUGUEIS',
    modulo: 'ALUGUEIS',
    icone: CalendarDays,
  },
  {
    caminho: '/assinaturas',
    titulo: 'Assinaturas',
    codigo: 'ASSINATURAS',
    grupo: ASSINATURAS,
    nomeNoGrupo: 'Assinaturas',
    modulo: 'ASSINATURAS',
  },
  {
    caminho: '/assinaturas/planos',
    titulo: 'Planos de assinatura',
    codigo: 'PLANOS_ASSINATURA',
    grupo: ASSINATURAS,
    nomeNoGrupo: 'Planos',
    modulo: 'ASSINATURAS',
  },
  {
    caminho: '/assinaturas/caixa-mes',
    titulo: 'Caixa do mês',
    codigo: 'CAIXA_ASSINATURA',
    grupo: ASSINATURAS,
    nomeNoGrupo: 'Caixa do mês',
    modulo: 'ASSINATURAS',
  },
  {
    caminho: '/assinaturas/painel',
    titulo: 'Painel de assinaturas',
    codigo: 'PAINEL_ASSINATURAS',
    grupo: ASSINATURAS,
    nomeNoGrupo: 'Painel',
    modulo: 'ASSINATURAS',
  },
  {
    caminho: '/exportar-dados',
    titulo: 'Exportar a empresa em planilhas',
    codigo: 'EXPORTAR_DADOS',
    grupo: UTILITARIOS,
    nomeNoGrupo: 'Exportar tudo',
  },
  {
    caminho: '/painel-tv',
    titulo: 'Painel de TV',
    codigo: 'PAINEL_TV',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/atalhos',
    titulo: 'Central de atalhos',
    codigo: 'ATALHOS',
    grupo: UTILITARIOS,
  },
  // Além do próprio acesso, cada aba segue a tela de onde vêm os documentos ou as etiquetas.
  {
    caminho: '/impressao-lote',
    titulo: 'Impressão em lote',
    codigo: 'IMPRESSAO_LOTE',
    exigeUma: ['VENDAS', 'ORDENS_SERVICO', 'NOTAS_FISCAIS', 'ETIQUETAS_ENVIO', 'ETIQUETAS'],
    grupo: UTILITARIOS,
  },
  {
    caminho: '/saude',
    titulo: 'Saúde do sistema',
    codigo: 'SAUDE',
    grupo: UTILITARIOS,
  },
  {
    caminho: '/atualizacao',
    titulo: 'Atualização',
    soAdministrador: true,
    grupo: UTILITARIOS,
  },
  {
    caminho: '/novidades',
    titulo: 'O que mudou',
    grupo: UTILITARIOS,
  },
  // Abre Configurações já no bloco do backup, que só o administrador vê.
  {
    caminho: '/backup',
    titulo: 'Backup',
    soAdministrador: true,
    grupo: UTILITARIOS,
  },
  {
    caminho: '/lixeira',
    titulo: 'Lixeira',
    codigo: 'LIXEIRA',
    grupo: UTILITARIOS,
  },
  // Aberta a todos, pelas preferências de cada um. As abas da empresa pedem o acesso CONFIGURACOES.
  {
    caminho: '/configuracoes',
    titulo: 'Configurações',
    icone: Settings,
  },
  {
    caminho: '/auditoria',
    titulo: 'Auditoria',
    codigo: 'AUDITORIA',
    icone: History,
  },
  {
    caminho: '/liberacoes',
    titulo: 'Central de liberações',
    codigo: 'LIBERACOES',
    icone: ShieldCheck,
  },
]

export function podeAbrir(
  tela: Tela,
  sessao: Sessao,
  ligado: {
    regimeCaixa: boolean
    transferenciaEmpresas: boolean
    recursos?: RecursosVenda
    /** Os da empresa em uso; sem a lista, todos. */
    modulos?: Modulo[]
  },
): boolean {
  if (tela.modulo && ligado.modulos && !ligado.modulos.includes(tela.modulo)) return false
  if (tela.moduloAdicional && ligado.modulos && !ligado.modulos.includes(tela.moduloAdicional)) return false
  if (tela.recurso && !ligado.recursos?.[tela.recurso]) return false
  if (tela.regimeCaixa && !ligado.regimeCaixa) return false
  if (tela.transferencia && !ligado.transferenciaEmpresas) return false
  if (sessao.cargo === 'ADMINISTRADOR') return true
  if (tela.exigeUma && !tela.exigeUma.some((codigo) => sessao.telas.includes(codigo))) return false
  return !tela.soAdministrador && (!tela.codigo || sessao.telas.includes(tela.codigo))
}

import type { SituacaoEstoque } from './comum'

/** Datas no formato AAAA-MM-DD. */
export interface Periodo {
  dataInicio: string
  dataFim: string
}

export interface RelatorioVendas {
  quantidadeTotal: number
  totalGeral: number
  /** Soma dos itens, antes do desconto, dos impostos e dos juros. */
  subtotal: number
  desconto: number
  /** Tributos somados ao total, por fora do preço. */
  impostos: number
  /** Só das vendas parceladas com taxa. */
  juros: number
  /** O que o total gravado tem a mais ou a menos que a conta das vendas, com sinal. */
  diferenca: number
  /** Devoluções das vendas do período. O totalGeral já está sem elas. */
  devolvido: number
  ticketMedio: number
  itensVendidos: number
  /** Sem contar a venda avulsa. */
  clientesAtendidos: number
  /** Só os dias com venda, em ordem. */
  porDia: { data: string; quantidade: number; total: number }[]
  pagamentos: GrupoVendas[]
  vendedores: GrupoVendas[]
  /** Do que mais comprou ao que menos comprou, sem a venda avulsa. */
  clientes: ClienteRelatorio[]
  /** Do que mais faturou ao que menos faturou. */
  produtos: ProdutoRelatorio[]
  /** Da mais nova à mais antiga. */
  vendas: VendaRelatorio[]
}

/** Vendas de uma forma de pagamento ou de um vendedor. */
export interface GrupoVendas {
  chave: string
  nome: string
  quantidade: number
  total: number
}

export interface ClienteRelatorio {
  id: number
  nome: string
  documento: string
  quantidade: number
  total: number
  ultimaCompra: string
}

export interface ProdutoRelatorio {
  id: number
  nome: string
  codigo: string
  categoria: string | null
  quantidade: number
  /** Com o desconto e sem os juros. */
  total: number
}

export interface VendaRelatorio {
  id: number
  data: string
  /** Nulo na venda avulsa. */
  cliente: string | null
  documento: string | null
  vendedor: string
  formaPagamento: string | null
  parcelas: number
  quantidadeItens: number
  subtotal: number
  desconto: number
  /** Tributos somados ao total, por fora do preço. */
  impostos: number
  juros: number
  diferenca: number
  /** Já sem o devolvido, como a quantidade de itens. */
  total: number
  creditoUsado: number
  devolvido: number
  itens: {
    nome: string
    codigo: string
    quantidade: number
    quantidadeDevolvida: number
    precoUnitario: number
    descontoUnitario: number
    /** Com o desconto do item. */
    total: number
  }[]
}

export interface RelatorioEstoqueItem {
  nomeProduto: string
  codigo: string
  quantidade: number
  status: SituacaoEstoque
}

export interface FaturamentoMes {
  /** Abreviação do mês devolvida pelo PostgreSQL, em inglês. */
  mes: string
  /** Antes do desconto. */
  receitaBruta: number
  /** O que ficou na loja: com desconto, impostos somados e juros, sem as devoluções. */
  receitaLiquida: number
}

export interface ProdutoVendidoPeriodo {
  produtoId: number
  produto: string
  quantidadeVendida: number
}

export interface ProdutoMaisVendido {
  produtoId: number
  nome: string
  codigo: string
  categoria: string | null
  precoVenda: number
  totalVendido: number
  totalFaturado: number
}

export interface ClienteCompras {
  nome: string
  cpf: string
  qtdCompras: number
  totalCompras: number
}

export type ClasseAbc = 'A' | 'B' | 'C'

export interface CurvaAbc {
  total: number
  /** Sempre A, B e C, nessa ordem. */
  classes: {
    classe: ClasseAbc
    quantidadeProdutos: number
    total: number
    /** De 0 a 100, como nos produtos. */
    participacao: number
  }[]
  /** Do que mais faturou ao que menos faturou. */
  produtos: ProdutoCurvaAbc[]
  /** Os ativos sem venda no período. */
  semGiro: { id: number; nome: string; codigo: string; categoria: string | null; novo: boolean }[]
}

export interface ProdutoCurvaAbc extends ProdutoRelatorio {
  participacao: number
  /** Somada à dos produtos que faturaram mais. */
  acumulado: number
  classe: ClasseAbc
  /** Nulos quando falta o custo. */
  lucro: number | null
  classeLucro: ClasseAbc | null
}

export interface RelatorioServicos {
  linhas: {
    data: string
    ordemId: number | null
    cliente: string
    descricao: string
    valor: number
    receita: boolean
    notas: string | null
    iss: number | null
  }[]
  receita: number
  issDasNotas: number
  issPrevisto: number
  semAliquota: number
}

import type { SituacaoEstoque } from './comum'

/** Datas no formato AAAA-MM-DD. */
export interface Periodo {
  dataInicio: string
  dataFim: string
}

export interface RelatorioVendas {
  quantidadeTotal: number
  totalGeral: number
  /** Total por forma de pagamento. Venda sem forma entra em OUTROS. */
  porPagamento: Record<string, number>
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
  /** O que foi pago, com desconto e juros. */
  receitaLiquida: number
}

export interface ProdutoVendidoPeriodo {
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

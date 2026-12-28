import type { SituacaoEstoque } from './comum'

export interface ItemEstoque {
  produtoId: number
  nomeProduto: string
  codigo: string
  categoria: string | null
  quantidade: number
  estoqueMinimo: number
  status: SituacaoEstoque
  corredor: string | null
  prateleira: string | null
  gaveta: string | null
}

export interface PosicaoEstoque {
  items: ItemEstoque[]
  /** Só os itens com situação BAIXO ou CRITICO. */
  alertas: ItemEstoque[]
}

export interface MovimentoEstoque {
  produtoId: number
  quantidade: number
  /** Obrigatório no ajuste. */
  motivo?: string
}

export type TipoMovimentoEstoque =
  | 'INICIAL'
  | 'CADASTRO'
  | 'EDICAO'
  | 'ENTRADA'
  | 'ENTRADA_NOTA'
  | 'AJUSTE'
  | 'VENDA'
  | 'CANCELAMENTO'
  | 'DEVOLUCAO'
  | 'TRANSFERENCIA'
  | 'DEVOLUCAO_FORNECEDOR'
  | 'PRODUCAO'
  | 'PERDA'
  | 'ASSINATURA'

export interface MovimentoKardex {
  id: number
  data: string
  tipo: TipoMovimentoEstoque
  /** Positiva na entrada e negativa na saída. */
  quantidade: number
  /** Estoque depois do movimento. */
  saldo: number
  custoUnitario: number
  vendaId: number | null
  devolucaoId: number | null
  entradaId: number | null
  /** Número da nota do fornecedor. */
  documento: string | null
  /** Nulo quando foi o próprio sistema. */
  funcionario: string | null
  motivo: string | null
  /** Onde o estoque mudou. O saldo é o total da empresa. */
}

export interface Kardex {
  produtoId: number
  produto: string
  codigo: string
  /** Nulo sem nenhuma movimentação. */
  historicoDesde: string | null
  saldoInicial: number
  entradas: number
  saidas: number
  saldoFinal: number
  movimentos: MovimentoKardex[]
}

/** O resumo do kardex de um produto no período. */
export interface MovimentacaoProduto {
  produtoId: number
  produto: string
  codigo: string
  categoria: string | null
  saldoInicial: number
  entradas: number
  saidas: number
  saldoFinal: number
}

export interface EstoqueAtualizado {
  produtoId: number
  novaQuantidade: number
}

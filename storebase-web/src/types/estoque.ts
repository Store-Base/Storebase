import type { SituacaoEstoque } from './comum'

export interface ItemEstoque {
  produtoId: number
  nomeProduto: string
  codigo: string
  categoria: string | null
  quantidade: number
  estoqueMinimo: number
  status: SituacaoEstoque
}

export interface PosicaoEstoque {
  items: ItemEstoque[]
  /** Só os itens com situação BAIXO ou CRITICO. */
  alertas: ItemEstoque[]
}

export interface MovimentoEstoque {
  produtoId: number
  quantidade: number
}

export interface EstoqueAtualizado {
  produtoId: number
  novaQuantidade: number
}

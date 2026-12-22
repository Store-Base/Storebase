import type { ProdutoDoItem } from './produto'

export type StatusOrcamento = 'ABERTO' | 'FECHADO'

export interface ItemOrcamento {
  orcamentoId: number
  produto: ProdutoDoItem
  quantidade: number
  precoUnitario: number
  subtotal: number
}

export interface Orcamento {
  id: number
  valorTotal: number
  /** Igual a valorTotal. */
  total: number
  status: StatusOrcamento
  /** Zero quando não há cliente vinculado. */
  clienteId: number
  usuarioId: number
  nomeComprador: string
  /** Igual a nomeComprador. */
  clienteNome: string
  cpfCnpj: string
  data: string | null
  itens: ItemOrcamento[]
}

export interface OrcamentoEntrada {
  clienteId?: number | null
  usuarioId: number
  clienteNome: string
  total: number
  itens: { produtoId: number; quantidade: number; precoUnitario: number }[]
}

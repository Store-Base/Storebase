import type { SituacaoEstoque } from './comum'

export type StatusPedidoCompra = 'ABERTO' | 'RECEBIDO' | 'CANCELADO'

export interface PedidoCompra {
  id: number
  fornecedorId: number
  fornecedor: string
  documentoFornecedor: string | null
  /** Data e hora ISO, sem fuso. */
  data: string
  /** AAAA-MM-DD. */
  previsao: string | null
  status: StatusPedidoCompra
  observacao: string | null
  /** A entrada por nota que recebeu o pedido. */
  entradaId: number | null
  funcionario: string
  valorTotal: number
  itens: {
    produtoId: number
    nome: string
    codigo: string
    quantidade: number
    custoUnitario: number
    unidade: string | null
    fator: number | null
  }[]
}

export interface PedidoCompraEntrada {
  fornecedorId: number
  previsao: string | null
  observacao: string | null
  itens: {
    produtoId: number
    quantidade: number
    custoUnitario: number
    unidade?: string | null
    fator?: number | null
  }[]
}

/** Produto abaixo do estoque mínimo. */
export interface SugestaoCompra {
  produtoId: number
  nome: string
  codigo: string
  quantidade: number
  estoqueMinimo: number
  situacao: SituacaoEstoque
  custo: number
  /** De quem veio ou a quem foi pedido por último. */
  fornecedorId: number | null
  /** Unidades em pedidos em aberto. */
  jaPedido: number
}

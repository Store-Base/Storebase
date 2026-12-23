/** Cada empresa tem os próprios produtos, clientes, estoque, vendas e configurações. */
export interface Empresa {
  id: number
  nome: string
  ativa: boolean
}

/** Loja de uma empresa, com o estoque separado. A de id 1 é a principal. */
export interface Loja {
  id: number
  nome: string
  endereco: string | null
  ativa: boolean
}

export interface LojaEntrada {
  nome: string
  endereco: string
  ativa: boolean
}

export interface ItemTransferencia {
  produtoId: number
  produto: string
  codigo: string
  quantidade: number
}

export interface Transferencia {
  id: number
  /** Data e hora ISO, sem fuso. */
  data: string
  origem: string
  destino: string
  funcionario: string
  observacao: string | null
  itens: ItemTransferencia[]
}

export interface TransferenciaEntrada {
  origemId: number
  destinoId: number
  observacao: string
  itens: { produtoId: number; quantidade: number }[]
}

export interface EstoqueNaLoja {
  lojaId: number
  loja: string
  quantidade: number
}

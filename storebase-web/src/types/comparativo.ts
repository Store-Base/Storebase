/** As vendas são do período; o estoque é o de agora. */
export interface LinhaComparativo {
  empresaId: number
  empresa: string
  lojaId: number
  loja: string
  lojaAtiva: boolean
  vendas: number
  /** Total das vendas menos o devolvido. */
  faturamento: number
  desconto: number
  devolvido: number
  itens: number
  estoque: number
  /** Pelo custo. */
  valorEstoque: number
  abaixoDoMinimo: number
}

export interface Comparativo {
  linhas: LinhaComparativo[]
}

/** O que a tela precisa para remontar o carrinho. Os descontos ficam como foram digitados. */
export interface ConteudoEspera {
  entrega: boolean
  observacoes: string
  formaPagamento: string
  parcelas: number
  taxaJuros: string
  /** O desconto no total; o de cada item fica no item. */
  desconto: string
  descontoEmPercentual: boolean
  itens: {
    produtoId: number
    quantidade: number
    desconto: string
    descontoEmPercentual: boolean
    cfop: string
    cst: string
  }[]
}

export interface VendaEspera {
  id: number
  /** Como reconhecer a venda, principalmente sem cliente. */
  identificacao: string | null
  clienteId: number | null
  cliente: string | null
  funcionario: string
  unidades: number
  /** Aos preços de quando foi guardada, sem desconto nem juros. */
  valorItens: number
  criadaEm: string
  atualizadaEm: string
  conteudo: ConteudoEspera
}

export interface VendaEsperaEntrada {
  clienteId: number | null
  identificacao: string | null
  conteudo: ConteudoEspera
}

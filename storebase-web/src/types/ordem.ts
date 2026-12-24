export type StatusOrdem =
  | 'ABERTA'
  | 'EM_ANDAMENTO'
  | 'AGUARDANDO'
  | 'PRONTA'
  | 'ENTREGUE'
  | 'CANCELADA'

export interface Peca {
  produtoId: number
  nome: string
  codigo: string
  quantidade: number
  precoUnitario: number
  subtotal: number
}

export interface OrdemServico {
  id: number
  lojaId: number
  loja: string
  clienteId: number
  cliente: string
  equipamento: string
  defeito: string
  servico: string | null
  observacoes: string | null
  tecnicoId: number | null
  tecnico: string | null
  /** AAAA-MM-DD. */
  previsao: string | null
  valorServico: number
  status: StatusOrdem
  abertaEm: string
  encerradaEm: string | null
  /** Venda das peças, gerada na entrega. */
  pedidoId: number | null
  /** Mão de obra lançada a receber na entrega. */
  contaReceberId: number | null
  itens: Peca[]
  totalPecas: number
  total: number
}

export interface OrdemEntrada {
  clienteId: number
  equipamento: string
  defeito: string
  servico: string
  observacoes: string
  tecnicoId: number | null
  previsao: string | null
  valorServico: number
  itens: { produtoId: number; quantidade: number }[]
}

export interface EntregaOrdem {
  /** Nulo quando não há o que receber agora. */
  formaPagamento: string | null
  parcelas: number
  impostosSomados: number
  maoDeObraRecebida: boolean
  vencimento: string | null
}

export interface Tecnico {
  id: number
  nome: string
}

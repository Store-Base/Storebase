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

export type Prioridade = 'BAIXA' | 'NORMAL' | 'ALTA' | 'URGENTE'

export interface DetalhesOrdem {
  marcaModelo: string | null
  numeroSerie: string | null
  acessorios: string | null
  prioridade: Prioridade
  garantiaDias: number | null
  laudo: string | null
  aprovacao: 'PENDENTE' | 'APROVADO' | 'RECUSADO'
  aprovacaoPor: string | null
  aprovacaoEm: string | null
}

export interface ItemServico {
  servicoId: number | null
  descricao: string
  quantidade: number
  precoUnitario: number
  codigo: string | null
  aliquotaIss: number | null
}

export interface HistoricoOrdem {
  data: string
  quem: string
  texto: string
}

export interface OrdemServico {
  id: number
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
  detalhes: DetalhesOrdem
  servicos: (ItemServico & { subtotal: number })[]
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
  marcaModelo: string
  numeroSerie: string
  acessorios: string
  prioridade: Prioridade
  garantiaDias: number | null
  laudo: string
  servicos: ItemServico[]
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

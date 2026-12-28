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
  /** O item do cliente que veio para o atendimento. */
  itemId: number | null
  /** A etapa escolhida; só vale se for da situação atual. */
  etapaId: number | null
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
  /** Só na abertura: a ordem nova copia a lista de conferência deste modelo. */
  modeloId?: number | null
  itemId: number | null
}

export interface EtapaOrdem {
  /** Zero na etapa nova. */
  id: number
  nome: string
  situacao: Exclude<StatusOrdem, 'ENTREGUE' | 'CANCELADA'>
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

export interface ModeloOrdem {
  id: number
  nome: string
  equipamento: string | null
  defeito: string | null
  servico: string | null
  garantiaDias: number | null
  itens: { produtoId: number; nome: string; quantidade: number; precoUnitario: number }[]
  servicos: ItemServico[]
  conferencia: string[]
}

export interface ModeloEntrada extends Omit<ModeloOrdem, 'id' | 'itens'> {
  itens: { produtoId: number; quantidade: number }[]
}

export interface ItemConferencia {
  id: number
  texto: string
  feitoEm: string | null
  feitoPor: string | null
}

export type SituacaoHorario = 'MARCADA' | 'CONFIRMADA' | 'ATENDIDA' | 'FALTOU'

export interface Compromisso {
  id: number
  /** Nulo na reserva: tem cliente e serviço, sem ordem. */
  ordemId: number | null
  clienteId: number | null
  servicoId: number | null
  situacao: SituacaoHorario
  cliente: string
  /** Na reserva, o nome do serviço. */
  equipamento: string
  status: StatusOrdem | null
  tecnicoId: number
  tecnico: string
  data: string
  /** HH:MM:SS, ou nulo quando só o dia está marcado. */
  inicio: string | null
  minutos: number
  visita: boolean
  endereco: string | null
  km: number | null
  valorDeslocamento: number | null
  cobrado: boolean
  observacao: string | null
}

export interface CompromissoEntrada {
  ordemId: number | null
  clienteId?: number | null
  servicoId?: number | null
  tecnicoId: number
  data: string
  inicio: string | null
  minutos: number
  visita: boolean
  endereco: string | null
  km: number | null
  valorDeslocamento: number | null
  observacao: string | null
}

export interface TecnicoAgenda extends Tecnico {
  minutosDia: number
}

export interface PeriodoAgenda {
  tecnicos: TecnicoAgenda[]
  agendamentos: Compromisso[]
}

export interface ConfiguracaoOrdem {
  minutosDia: number
  valorHora: number
  valorKm: number
  taxaVisita: number
}

export interface TempoOrdem {
  apontamentos: {
    id: number
    usuarioId: number
    quem: string
    inicio: string
    fim: string | null
    motivo: string | null
    concluiu: boolean
    minutos: number
  }[]
  gastoMinutos: number
  previstoMinutos: number
  valorHora: number
  meuApontamentoAberto: number | null
}

export interface PecasDaOrdem {
  pecas: { produtoId: number; nome: string; precisa: number; reservado: number; aCaminho: number; falta: number }[]
  pedidos: { pedidoCompraId: number; fornecedor: string; previsao: string | null; situacao: string }[]
}

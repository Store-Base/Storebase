export type PeriodicidadeAssinatura = 'MENSAL' | 'BIMESTRAL' | 'TRIMESTRAL' | 'SEMESTRAL' | 'ANUAL'

export type TipoMultaAssinatura = 'PERCENTUAL' | 'FIXO'

export type SituacaoAssinatura = 'ATIVA' | 'PAUSADA' | 'INADIMPLENTE' | 'CANCELADA'

export type TipoEventoAssinatura =
  | 'ADESAO'
  | 'COBRANCA'
  | 'USO'
  | 'TROCA_PLANO'
  | 'PAUSA'
  | 'RETOMADA'
  | 'INADIMPLENCIA'
  | 'REGULARIZACAO'
  | 'CANCELAMENTO'
  | 'CAIXA_ENTREGUE'
  | 'CAIXA_ESTORNADA'

export type SituacaoEntregaCaixa = 'PENDENTE' | 'ENTREGUE' | 'CANCELADA'

export interface ItemCaixaAssinatura {
  produtoId: number
  produto: string
  unidade: string
  quantidade: number
  estoqueAtual: number
}

export interface ItemCaixaEntrada {
  produtoId: number
  quantidade: number
}

export interface PlanoAssinatura {
  id: number
  nome: string
  descricao: string | null
  valor: number
  periodicidade: PeriodicidadeAssinatura
  limiteUsos: number | null
  diasTolerancia: number
  fidelidadeMeses: number | null
  multaCancelamento: number | null
  multaTipo: TipoMultaAssinatura | null
  planoContaId: number | null
  planoConta: string | null
  incluiCaixa: boolean
  ativo: boolean
  assinaturasAtivas: number
  itensCaixa: ItemCaixaAssinatura[]
}

export interface PlanoAssinaturaEntrada {
  nome: string
  descricao: string | null
  valor: number
  periodicidade: PeriodicidadeAssinatura
  limiteUsos: number | null
  diasTolerancia: number
  fidelidadeMeses: number | null
  multaCancelamento: number | null
  multaTipo: TipoMultaAssinatura | null
  planoContaId: number | null
  incluiCaixa: boolean
  ativo?: boolean
  itensCaixa: ItemCaixaEntrada[]
}

export interface AssinaturaResumo {
  id: number
  clienteId: number
  cliente: string
  celularCliente: string | null
  aceitaMensagens: boolean
  planoId: number
  plano: string
  situacao: SituacaoAssinatura
  valor: number
  periodicidade: PeriodicidadeAssinatura
  diaVencimento: number
  inicio: string
  proximaCobranca: string | null
  formaPagamento: string | null
  observacao: string | null
  pausadaEm: string | null
  retornoPrevisto: string | null
  motivoPausa: string | null
  canceladaEm: string | null
  motivoCancelamento: string | null
  multaCancelamento: number | null
  limiteUsos: number | null
  usosNoCiclo: number
  incluiCaixa: boolean
  cobrancasVencidas: number
  valorVencido: number
  diasAtraso: number
}

export interface EventoAssinatura {
  id: number
  tipo: TipoEventoAssinatura
  descricao: string
  funcionario: string | null
  criadoEm: string
}

export interface CobrancaAssinatura {
  id: number
  assinaturaId: number
  competencia: string
  contaReceberId: number
  valor: number
  valorPago: number
  vencimento: string
  paga: boolean
  vencida: boolean
  cancelada: boolean
}

export interface UsoAssinatura {
  id: number
  assinaturaId: number
  competencia: string
  data: string
  quantidade: number
  observacao: string | null
  funcionario: string | null
  estornadoEm: string | null
  criadoEm: string
}

export interface AssinaturaDetalhe {
  assinatura: AssinaturaResumo
  cobrancas: CobrancaAssinatura[]
  usos: UsoAssinatura[]
  eventos: EventoAssinatura[]
}

export interface AdesaoAssinatura {
  clienteId: number
  planoId: number
  valor?: number
  periodicidade?: PeriodicidadeAssinatura
  diaVencimento: number
  inicio: string
  formaPagamento: string | null
  observacao: string | null
  gerarPrimeiraCobranca: boolean
}

export interface TrocaPlanoAssinatura {
  novoPlanoId: number
  novoValor?: number
  novaPeriodicidade?: PeriodicidadeAssinatura
  aplicarProximoCiclo: boolean
  diferencaProporcional: number | null
  observacao: string | null
}

export interface PausaAssinatura {
  retornoPrevisto: string | null
  motivo: string
}

export interface CancelamentoAssinatura {
  motivo: string
  cancelarCobrancasAbertas: boolean
  multa: number | null
  vencimentoMulta: string | null
}

export interface NovoUsoAssinatura {
  data: string
  quantidade: number
  observacao: string | null
}

export interface EntregaCaixaAssinatura {
  id: number
  assinaturaId: number
  clienteId: number
  cliente: string
  planoId: number
  plano: string
  competencia: string
  situacao: SituacaoEntregaCaixa
  entregueEm: string | null
  observacao: string | null
  funcionario: string | null
  itens: ItemCaixaAssinatura[]
}

export interface InadimplenteAssinatura {
  assinaturaId: number
  clienteId: number
  cliente: string
  celular: string | null
  aceitaMensagens: boolean
  plano: string
  situacao: SituacaoAssinatura
  parcelasVencidas: number
  valorVencido: number
  primeiroVencimento: string
  diasAtraso: number
  diasTolerancia: number
}

export interface ResumoPlanoPainel {
  planoId: number
  nome: string
  ativas: number
  receitaMensal: number
}

export interface MesPainelAssinatura {
  mes: string
  adesoes: number
  cancelamentos: number
  faturado: number
}

export interface RenovacaoProxima {
  assinaturaId: number
  cliente: string
  plano: string
  data: string
  valor: number
}

export interface PainelAssinaturas {
  receitaMensalRecorrente: number
  ativas: number
  pausadas: number
  inadimplentes: number
  canceladasNoMes: number
  taxaCancelamentoMes: number
  valorEmAberto: number
  valorVencido: number
  entregasPendentesMes: number
  porPlano: ResumoPlanoPainel[]
  ultimosMeses: MesPainelAssinatura[]
  proximasRenovacoes: RenovacaoProxima[]
}

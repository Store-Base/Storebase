export type SituacaoEntrega = 'PROGRAMADA' | 'EM_ROTA' | 'ENTREGUE' | 'FALHA' | 'CANCELADA'
export type AcaoEntrega = 'CADASTRO' | 'EDICAO' | 'DESPACHO' | 'RECEBIMENTO' | 'TENTATIVA' | 'REPROGRAMACAO' | 'CANCELAMENTO'
export interface EntregaFrota {
  id: number
  pedidoId: number | null
  destinatario: string
  endereco: string
  previsao: string
  observacoes: string | null
  situacao: SituacaoEntrega
  saidaId: number | null
  placa: string | null
  motorista: string | null
  recebidaPor: string | null
  motivo: string | null
  encerradaEm: string | null
  criadaEm: string
  vendaCancelada: boolean
  revisao: number
}
export interface EntradaEntrega {
  pedidoId: number | null
  destinatario: string
  endereco: string
  previsao: string
  observacoes: string | null
  revisao?: number
}
export interface VendaEntrega { id: number; destinatario: string | null; endereco: string; previsao: string | null }
export interface ViagemEntrega { id: number; placa: string; motorista: string; destino: string }
export interface EventoEntrega {
  id: number
  situacao: SituacaoEntrega
  acao: AcaoEntrega
  saidaId: number | null
  placa: string | null
  motorista: string | null
  previsao: string
  detalhe: string | null
  usuario: string | null
  registradaEm: string
}
export interface ItemEntrega { entrega: EntregaFrota; atrasada: boolean }
export interface PainelEntregas {
  registros: ItemEntrega[]
  resumo: { programadas: number; emRota: number; entregues: number; falhas: number; canceladas: number; atrasadas: number }
}

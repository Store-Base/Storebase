import type { MotoristaSaida, SituacaoSaida, VeiculoSaida } from './saidaVeiculo'

export type SituacaoReserva = 'AGENDADA' | 'UTILIZADA' | 'CANCELADA'
export type PrazoReserva = 'FUTURA' | 'EM_HORARIO' | 'VENCIDA' | 'ENCERRADA'
export type AcaoReserva = 'CADASTRO' | 'EDICAO' | 'UTILIZACAO' | 'CANCELAMENTO'

export interface EntradaReserva {
  veiculoId: number
  motoristaId: number
  solicitanteId: number
  inicio: string
  fim: string
  destino: string
  finalidade: string | null
  observacoes: string | null
}
export type EdicaoReserva = Omit<EntradaReserva, 'veiculoId' | 'motoristaId'> & { revisao: number }

export interface ReservaVeiculo extends EntradaReserva {
  id: number
  placa: string
  numeroFrota: string
  motoristaNome: string
  solicitanteNome: string
  situacao: SituacaoReserva
  saidaId: number | null
  saidaSituacao: SituacaoSaida | null
  criadaEm: string
  canceladaEm: string | null
  motivoCancelamento: string | null
  revisao: number
}
export interface OpcoesReserva {
  veiculos: VeiculoSaida[]
  motoristas: MotoristaSaida[]
  funcionarios: { id: number; nome: string }[]
  funcionarioAtual: number | null
}
export interface EventoReserva {
  id: number
  acao: AcaoReserva
  situacao: SituacaoReserva
  inicio: string
  fim: string
  solicitanteNome: string
  destino: string
  finalidade: string | null
  observacoes: string | null
  saidaId: number | null
  motivo: string | null
  usuarioNome: string | null
  registradaEm: string
}
export interface ItemReserva { reserva: ReservaVeiculo; prazo: PrazoReserva }
export interface PainelReservas {
  registros: ItemReserva[]
  resumo: { futuras: number; emHorario: number; vencidas: number; utilizadas: number; canceladas: number }
}

import type { StatusOrdem } from './ordem'
export type ConferenciaAssistencia = 'OK' | 'ATENCAO' | 'NAO_VERIFICADO' | 'NAO_SE_APLICA'
export type ResultadoAssistencia = 'APROVADO' | 'REPROVADO' | 'DISPENSADO' | 'INVALIDADO'
export type PrioridadeAssistencia = 'BAIXA' | 'NORMAL' | 'ALTA' | 'URGENTE'
export interface EquipamentoAssistencia {
  id: number
  clienteId: number
  cliente: string
  tipo: string
  descricao: string
  identificacao: string | null
  emAtendimento: boolean
}
export interface GarantiaAssistencia {
  ordemId: number
  garantiaAte: string
  encerradaEm: string
  servico: string | null
}
export interface EntradaAssistencia {
  itemId: number
  defeito: string
  carcaca: ConferenciaAssistencia
  tela: ConferenciaAssistencia
  energia: ConferenciaAssistencia
  conectores: ConferenciaAssistencia
  acessorios: string | null
  vistoria: string | null
  tecnicoId: number | null
  previsao: string | null
  prioridade: PrioridadeAssistencia
  ordemGarantiaId: number | null
}
export interface AtendimentoAssistencia extends Omit<EntradaAssistencia, 'tecnicoId' | 'prioridade'> {
  ordemId: number
  equipamento: string
  tipo: string
  identificacao: string | null
  recebidoPor: string
  recebidoEm: string
  cliente: string
  tecnico: string | null
  status: StatusOrdem
  aprovacao: 'PENDENTE' | 'APROVADO' | 'RECUSADO'
  total: number
  garantiaAte: string | null
  garantiaOrigemAte: string | null
  ultimoResultado: ResultadoAssistencia | null
  ultimoTesteEm: string | null
}
export interface TesteAssistencia {
  id: number
  resultado: ResultadoAssistencia
  detalhe: string
  usuario: string
  registradoEm: string
}
export interface PainelAssistencia {
  atendimentos: AtendimentoAssistencia[]
  abertas: number
  prontas: number
  atrasadas: number
  aguardandoTeste: number
  retornosGarantia: number
}

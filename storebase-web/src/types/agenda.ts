import type { EntidadeAuditoria } from './auditoria'
import type { Feriado } from './integracoes'

export type TipoVinculo =
  | 'CLIENTE'
  | 'FORNECEDOR'
  | 'ORDEM_SERVICO'
  | 'CONTA_PAGAR'
  | 'CONTA_RECEBER'
  | 'VENDA'
  | 'PEDIDO_COMPRA'
  | 'ASSINATURA'

export interface Tarefa {
  id: number
  titulo: string
  descricao: string | null
  responsavelId: number
  responsavel: string
  criadaPorId: number
  criadaPor: string
  /** AAAA-MM-DD */
  data: string
  /** Nula na tarefa do dia inteiro. */
  hora: string | null
  lembreteMinutos: number | null
  vinculoTipo: TipoVinculo | null
  vinculoId: number | null
  vinculo: string | null
  concluidaEm: string | null
  concluidaPor: string | null
}

export type TarefaEntrada = Pick<
  Tarefa,
  'titulo' | 'descricao' | 'data' | 'hora' | 'lembreteMinutos' | 'vinculoTipo' | 'vinculoId'
> & { responsavelId: number | null }

export interface EventoAgenda {
  tipo: TipoVinculo
  id: number
  data: string
  titulo: string
}

export interface MesAgenda {
  tarefas: Tarefa[]
  atrasadas: Tarefa[]
  eventos: EventoAgenda[]
  feriados: Feriado[]
}

export interface OpcaoAgenda {
  id: number
  nome: string
}

export interface ConfiguracaoAgenda {
  tarefaParaColega: boolean
  horaSemHorario: string
  mostrarContas: boolean
  mostrarOrdens: boolean
}

export interface ItemLixeira {
  entidade: EntidadeAuditoria
  id: number
  descricao: string
  data: string | null
  quem: string | null
}

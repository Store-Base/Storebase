/** O que o servidor manda quando barra uma ação. */
export interface Bloqueio {
  id: number
  titulo: string
  descricao: string
  /** A própria pessoa confirma com o motivo. */
  soAviso: boolean
  /** Já está na central, esperando resposta. */
  enviado: boolean
}

export type SituacaoLiberacao = 'PENDENTE' | 'APROVADA' | 'NEGADA' | 'USADA'

export type TipoBloqueio =
  | 'ABAIXO_CUSTO'
  | 'APROVACAO_CONTA'
  | 'INADIMPLENCIA'
  | 'LIMITE_CANCELAMENTOS'
  | 'LIMITE_DESCONTO'
  | 'LIMITE_GRUPO'
  | 'LIMITE_SANGRIA'

export interface Liberacao {
  id: number
  tipo: TipoBloqueio
  solicitanteId: number
  solicitante: string
  criadaEm: string
  descricao: string
  valor: number | null
  soAviso: boolean
  situacao: SituacaoLiberacao
  motivo: string | null
  decididaPor: string | null
  decididaEm: string | null
  resposta: string | null
}

export interface AvisosLiberacao {
  podeLiberar: boolean
  pendentes: number
  alertas: number
  minhas: Liberacao[]
}

export interface AlertaConduta {
  funcionario: string
  assunto: string
  nivel: 'PERTO' | 'NO_LIMITE' | 'FORA_DO_NORMAL'
  hoje: number
  limite: number | null
  normal: number | null
  dinheiro: boolean
}

export interface RegrasBloqueio {
  abaixoCusto: 'DESLIGADO' | 'AVISAR' | 'BLOQUEAR'
  liquidacaoLivre: boolean
  inadimplencia: boolean
  toleranciaDias: number
  valorMinimo: number
  limiteCancelamentos: number | null
  limiteDesconto: number | null
  limiteSangria: number | null
  avisoPercentual: number
  vezesNormal: number
  avisoTelegram: boolean
}

export interface LimiteFuncionario {
  funcionarioId: number
  nome?: string
  cancelamentos: number | null
  desconto: number | null
  sangria: number | null
}

/** Contas a pagar acima do limite esperam aprovação. Sem limite, não confere. */
export interface RegrasAprovacao {
  geral: { limite: number | null; propriaProibida: boolean }
  pessoas: { funcionarioId: number; nome: string; limite: number }[]
}

export interface ExcecaoInadimplencia {
  clienteId: number
  nome: string
  motivo: string
}

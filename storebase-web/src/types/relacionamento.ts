export type Perfil = 'NOVO' | 'FIEL' | 'OCASIONAL' | 'EM_RISCO' | 'PERDIDO'

export interface ConfiguracaoRelacionamento {
  alertaAniversario: boolean
  diasAniversario: number
  mensagemAniversario: string
  alertaSumidos: boolean
  diasSumido: number
  mensagemSumido: string
  comprasFiel: number
  diasNovo: number
  diasRisco: number
  diasPerdido: number
  vezesRisco: number
  vezesPerdido: number
}

export interface Aniversariante {
  id: number
  nome: string
  telefone: string | null
  celular: string | null
  proximo: string
  idade: number
  aceitaMensagens: boolean
}

export interface ClientePerfil {
  id: number
  nome: string
  telefone: string | null
  celular: string | null
  aceitaMensagens: boolean
  perfil: Perfil
  /** No primeiro dia do mês. Nulo para quem ainda não tinha comprado. */
  anterior: Perfil | null
  compras: number
  total: number
  ultima: string
  diasSemComprar: number
  ritmo: number | null
}

export interface Preferencia {
  campoId: number
  nome: string
  valor: string
}

export interface ResumoRelacionamento {
  perfil: Perfil | null
  preferencias: Preferencia[]
  grupo: string | null
  limiteGrupo: number | null
  devidoGrupo: number | null
  fazAniversario: boolean
}

export interface CampoPreferencia {
  id: number
  nome: string
  ativo: boolean
}

export interface GrupoClientes {
  id: number
  nome: string
  limiteFiado: number | null
  devido: number | null
  membros: { id: number; nome: string; devido: number | null }[]
}

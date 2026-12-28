import type { CodigoTela } from './funcionario'

export interface AcessoTemporario {
  id: number
  funcionarioId: number
  funcionario: string
  tela: CodigoTela
  inicio: string
  fim: string
  motivo: string
  liberadoPor: string
  encerradoEm: string | null
  valendo: boolean
}

/** Uma tela emprestada a quem está usando, com os segundos que faltam. */
export interface MeuAcesso {
  tela: CodigoTela
  segundos: number
}

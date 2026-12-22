import type { SituacaoEstoque } from '../types'

export const NOME_SITUACAO: Record<SituacaoEstoque, string> = {
  OK: 'OK',
  BAIXO: 'Baixo',
  CRITICO: 'Crítico',
}

import type { MomentoVistoria, SituacaoVistoria } from '../types'

export const MOMENTOS: Record<MomentoVistoria, string> = { ENTRADA: 'Entrada', SAIDA: 'Saída' }

export const SITUACOES_VISTORIA: Record<SituacaoVistoria, string> = {
  NAO_VISTO: 'Não visto',
  OK: 'Sem problema',
  PROBLEMA: 'Com problema',
}

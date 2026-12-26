import type { TipoBeneficio } from '../types/impostos'

export const UFS = 'AC AL AM AP BA CE DF ES GO MA MG MS MT PA PB PE PI PR RJ RN RO RR RS SC SE SP TO'.split(' ')

export const TIPOS_BENEFICIO: Record<TipoBeneficio, string> = {
  ISENCAO: 'Isenção',
  REDUCAO_BASE: 'Redução da base',
  DIFERIMENTO: 'Diferimento',
  SUSPENSAO: 'Suspensão',
  CREDITO_PRESUMIDO: 'Crédito presumido',
  OUTRO: 'Outro',
}

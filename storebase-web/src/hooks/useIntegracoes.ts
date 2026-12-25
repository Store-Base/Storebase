import { buscarIntegracoes } from '../services/integracoes'
import { useConsulta } from './useConsulta'

/** O que está ligado em Configurações. Nulo enquanto não chega: nada de fora aparece antes. */
export function useIntegracoes() {
  return useConsulta(buscarIntegracoes).dados
}

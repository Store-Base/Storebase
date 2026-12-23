import { temCaixaAberto } from '../services/caixa'
import { useConsulta } from './useConsulta'

/** Verdadeiro quando há caixa aberto. Falso com o regime desligado e enquanto carrega. */
export function useCaixaAberto(): boolean {
  return useConsulta(temCaixaAberto).dados ?? false
}

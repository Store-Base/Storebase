import { buscarNomesLocalizacao } from '../services/localizacao'
import { NOMES_PADRAO } from '../utils/localizacao'
import { useConsulta } from './useConsulta'

/** Como a empresa chama os três campos; até chegar, os nomes comuns. */
export function useNomesLocalizacao() {
  return useConsulta(buscarNomesLocalizacao).dados ?? NOMES_PADRAO
}

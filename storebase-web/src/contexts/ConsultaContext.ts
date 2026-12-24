import { createContext } from 'react'

/**
 * Verdadeiro quando a tela mostra dados de outra empresa que não a atual: nada ali pode ser alterado, porque as
 * gravações continuam indo para a empresa em que se está trabalhando.
 */
export const SomenteConsultaContext = createContext(false)

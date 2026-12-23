import { use } from 'react'
import { RegimeCaixaContext } from '../contexts/RegimeCaixaContext'

export function useRegimeCaixa() {
  const valor = use(RegimeCaixaContext)
  if (!valor) throw new Error('useRegimeCaixa precisa estar dentro do RegimeCaixaProvider.')
  return valor
}

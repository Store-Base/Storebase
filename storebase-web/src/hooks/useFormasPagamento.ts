import { use } from 'react'
import { FormasPagamentoContext } from '../contexts/FormasPagamentoContext'

export function useFormasPagamento() {
  const valor = use(FormasPagamentoContext)
  if (!valor) throw new Error('useFormasPagamento precisa estar dentro do FormasPagamentoProvider.')
  return valor
}

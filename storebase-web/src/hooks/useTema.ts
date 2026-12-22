import { use } from 'react'
import { TemaContext } from '../contexts/TemaContext'

export function useTema() {
  const valor = use(TemaContext)
  if (!valor) throw new Error('useTema precisa estar dentro do TemaProvider.')
  return valor
}

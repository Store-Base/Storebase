import { useContext } from 'react'
import { LocalContext } from '../contexts/LocalContext'

export function useLocal() {
  const valor = useContext(LocalContext)
  if (!valor) throw new Error('useLocal precisa estar dentro do LocalProvider.')
  return valor
}

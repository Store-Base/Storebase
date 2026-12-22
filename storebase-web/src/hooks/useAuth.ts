import { use } from 'react'
import { AuthContext } from '../contexts/AuthContext'

export function useAuth() {
  const valor = use(AuthContext)
  if (!valor) throw new Error('useAuth precisa estar dentro do AuthProvider.')
  return valor
}

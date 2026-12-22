import { createContext } from 'react'
import type { Sessao } from '../types'

export interface ValorAuth {
  /** Nula quando ninguém entrou. */
  sessao: Sessao | null
  entrar: (sessao: Sessao) => void
  sair: () => void
}

export const AuthContext = createContext<ValorAuth | null>(null)

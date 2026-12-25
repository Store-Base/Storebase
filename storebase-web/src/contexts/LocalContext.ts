import { createContext } from 'react'
import type { Empresa } from '../types'

export interface Local {
  /** As ativas em que a pessoa entra. */
  empresas: Empresa[]
  empresaId: number
  /** Troca e recarrega o sistema no Dashboard: nada da empresa anterior fica na tela. */
  trocar: (empresaId: number, destino?: string) => void
  /** Depois de cadastrar ou mudar uma empresa. */
  recarregar: () => void
}

export const LocalContext = createContext<Local | null>(null)

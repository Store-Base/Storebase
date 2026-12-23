import { createContext } from 'react'
import type { Empresa, Loja } from '../types'

export interface Local {
  /** As ativas em que a pessoa entra. */
  empresas: Empresa[]
  /** As ativas da empresa atual. */
  lojas: Loja[]
  empresaId: number
  lojaId: number
  /** Troca e recarrega o sistema no Dashboard: nada da empresa ou loja anterior fica na tela. */
  trocar: (empresaId: number, lojaId: number) => void
  /** Depois de cadastrar ou mudar uma empresa ou loja. */
  recarregar: () => void
}

export const LocalContext = createContext<Local | null>(null)

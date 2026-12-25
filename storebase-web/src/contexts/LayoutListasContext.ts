import { createContext } from 'react'
import type { ColunaGuardada } from '../utils/layoutLista'

export interface LayoutListas {
  /** O que a pessoa guardou, pelo nome da lista. */
  layouts: Record<string, ColunaGuardada[]>
  /** Nulo volta ao padrão. */
  guardar: (lista: string, colunas: ColunaGuardada[] | null) => Promise<void>
}

export const LayoutListasContext = createContext<LayoutListas | null>(null)

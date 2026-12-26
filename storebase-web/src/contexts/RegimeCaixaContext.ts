import { createContext } from 'react'
import type { RecursosVenda } from '../types/recursos'

export interface ValorRegimeCaixa {
  /** Falso até a configuração carregar. */
  regimeCaixa: boolean
  /** Falso até a configuração carregar. */
  transferenciaEmpresas: boolean
  /** As funções de venda que a empresa ligou; indefinido até carregar. */
  recursos?: RecursosVenda
  carregando: boolean
  /** Depois de mudar a configuração. */
  recarregar: () => void
}

export const RegimeCaixaContext = createContext<ValorRegimeCaixa | null>(null)

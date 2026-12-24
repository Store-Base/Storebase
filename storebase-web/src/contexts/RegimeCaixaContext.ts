import { createContext } from 'react'

export interface ValorRegimeCaixa {
  /** Falso até a configuração carregar. */
  regimeCaixa: boolean
  /** Falso até a configuração carregar. */
  transferenciaEmpresas: boolean
  carregando: boolean
  /** Depois de mudar a configuração. */
  recarregar: () => void
}

export const RegimeCaixaContext = createContext<ValorRegimeCaixa | null>(null)

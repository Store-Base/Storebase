import { createContext } from 'react'
import type { FormaPagamento } from '../types'

export interface ValorFormasPagamento {
  /** Vazia até o cadastro carregar. Traz também as desativadas. */
  formas: FormaPagamento[]
  /** Nome da forma gravada na venda, mesmo que ela esteja desativada. */
  nomeForma: (codigo: string | null) => string
  /** Depois de mudar o cadastro. */
  recarregar: () => void
}

export const FormasPagamentoContext = createContext<ValorFormasPagamento | null>(null)

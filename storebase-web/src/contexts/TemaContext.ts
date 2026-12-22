import { createContext } from 'react'
import type { Tema } from '../utils/tema'

export interface ValorTema {
  /** O que a pessoa escolheu. */
  tema: Tema
  /** O que está na tela, já resolvido quando a escolha é "sistema". */
  escuro: boolean
  mudarTema: (tema: Tema) => void
}

export const TemaContext = createContext<ValorTema | null>(null)

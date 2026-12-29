import { createContext } from 'react'
import type { Idioma } from '../utils/idioma'
import type { Leitura } from '../utils/leitura'
import type { NomePaleta } from '../utils/paletas'
import type { Tema } from '../utils/tema'

export interface ValorTema {
  /** O que a pessoa escolheu. */
  tema: Tema
  /** O que está na tela, já resolvido quando a escolha é "sistema". */
  escuro: boolean
  mudarTema: (tema: Tema) => void
  /** Cores escolhidas pela pessoa; nulo são as da empresa. */
  paleta: NomePaleta | null
  mudarPaleta: (paleta: NomePaleta | null) => void
  calculadora: boolean
  mudarCalculadora: (mostrar: boolean) => void
  /** Tamanho das letras, espaços e contraste. */
  leitura: Leitura
  mudarLeitura: (leitura: Leitura) => void
  /** Idioma da interface por funcionário (fiscal continua em português). */
  idioma: Idioma
  mudarIdioma: (idioma: Idioma) => void
}

export const TemaContext = createContext<ValorTema | null>(null)

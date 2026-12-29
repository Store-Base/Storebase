import type { Idioma } from '../utils/idioma'
import type { Leitura } from '../utils/leitura'
import type { NomePaleta } from '../utils/paletas'
import type { Tema } from '../utils/tema'

/** O que é só de quem está usando, guardado no login. */
export interface Preferencias extends Leitura {
  tema: Tema
  /** Nulo: as cores da empresa. */
  paleta: NomePaleta | null
  calculadora: boolean
  idioma: Idioma
}

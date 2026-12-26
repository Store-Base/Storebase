import type { NomePaleta } from '../utils/paletas'

/** Como o sistema aparece na empresa. Nulos: o padrão. */
export interface Aparencia {
  cor: string | null
  logo: string | null
  /** Paleta pronta da empresa; nulo é o azul. */
  tema: NomePaleta | null
}

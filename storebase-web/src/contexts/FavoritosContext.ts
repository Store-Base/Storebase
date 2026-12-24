import { createContext } from 'react'
import type { Favorito } from '../types/favorito'

export interface ValorFavoritos {
  /** Vazia até carregar. */
  favoritos: Favorito[]
  carregando: boolean
  recarregar: () => void
}

export const FavoritosContext = createContext<ValorFavoritos>({
  favoritos: [],
  carregando: false,
  recarregar: () => {},
})

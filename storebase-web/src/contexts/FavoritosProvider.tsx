import { type ReactNode, useMemo } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { listarFavoritos } from '../services/favoritos'
import { FavoritosContext } from './FavoritosContext'

/** Os relatórios favoritos aparecem no menu e nas telas de relatório. */
export function FavoritosProvider({ children }: { children: ReactNode }) {
  const { ultimosDados, carregando, recarregar } = useConsulta(listarFavoritos)
  const valor = useMemo(
    () => ({ favoritos: ultimosDados ?? [], carregando, recarregar }),
    [ultimosDados, carregando, recarregar],
  )
  return <FavoritosContext value={valor}>{children}</FavoritosContext>
}

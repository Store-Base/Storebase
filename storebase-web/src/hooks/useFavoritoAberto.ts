import { use, useEffect, useEffectEvent } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { FavoritosContext } from '../contexts/FavoritosContext'
import type { FiltrosFavorito } from '../types/favorito'

/** Aplica o favorito do endereço, cada vez que alguém o escolhe no menu ou na própria tela. */
export function useFavoritoAberto(aplicar: (filtros: FiltrosFavorito) => void) {
  const { pathname, key } = useLocation()
  const [parametros] = useSearchParams()
  const { favoritos } = use(FavoritosContext)
  const id = favoritos.find(
    (favorito) => favorito.tela === pathname && favorito.id === Number(parametros.get('favorito')),
  )?.id

  const abrir = useEffectEvent(() => {
    const favorito = favoritos.find((outro) => outro.id === id)
    if (favorito) aplicar(favorito.filtros)
  })
  useEffect(() => {
    if (id) abrir()
  }, [id, key])
}

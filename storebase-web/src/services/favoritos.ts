import type { Favorito } from '../types/favorito'
import { http } from './http'

export async function listarFavoritos(): Promise<Favorito[]> {
  return (await http.get<Favorito[]>('/favoritos')).data
}

/** Devolve o id. */
export async function salvarFavorito(favorito: Omit<Favorito, 'id'>, id?: number): Promise<number> {
  if (id) {
    await http.put(`/favoritos/${id}`, favorito)
    return id
  }
  return (await http.post<{ id: number }>('/favoritos', favorito)).data.id
}

export async function excluirFavorito(id: number): Promise<void> {
  await http.delete(`/favoritos/${id}`)
}

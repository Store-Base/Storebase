import type { Categoria, CategoriaEntrada } from '../types'
import { http } from './http'

export async function listarCategorias(): Promise<Categoria[]> {
  return (await http.get<Categoria[]>('/categorias')).data
}

export async function cadastrarCategoria(categoria: CategoriaEntrada): Promise<void> {
  await http.post('/categorias', categoria)
}

/** O nome novo passa para os produtos da categoria. */
export async function atualizarCategoria(id: number, categoria: CategoriaEntrada): Promise<void> {
  await http.put(`/categorias/${id}`, categoria)
}

/** O servidor recusa se algum produto usa a categoria. */
export async function excluirCategoria(id: number): Promise<void> {
  await http.delete(`/categorias/${id}`)
}

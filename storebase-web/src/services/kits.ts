import type { Produto } from '../types'
import { http } from './http'

export interface ComponenteKit {
  produtoId: number
  nome: string
  codigo: string
  quantidade: number
  custo: number
  precoVenda: number
  estoque: number
}

export interface Kit {
  produto: Produto
  componentes: ComponenteKit[]
}

export interface KitEntrada {
  nome: string
  codigo: string
  precoVenda: number
  categoria: string | null
  codigoBarras: string
  componentes: { produtoId: number; quantidade: number }[]
}

export async function listarKits(): Promise<Kit[]> {
  return (await http.get<Kit[]>('/kits')).data
}

export async function cadastrarKit(kit: KitEntrada): Promise<void> {
  await http.post('/kits', kit)
}

export async function atualizarKit(id: number, kit: KitEntrada): Promise<void> {
  await http.put(`/kits/${id}`, kit)
}

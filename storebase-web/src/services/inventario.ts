import type { Localizacao } from '../types'
import { http } from './http'

export interface Inventario {
  id: number
  categoria: string | null
  observacao: string | null
  status: 'ABERTO' | 'APLICADO' | 'CANCELADO'
  abertoEm: string
  abertoPor: string | null
  fechadoEm: string | null
  fechadoPor: string | null
  itens: number
}

export interface ItemInventario {
  produtoId: number
  nome: string
  codigo: string
  contado: number
  /** O que o sistema tinha quando o produto foi contado. */
  sistema: number
  local: Localizacao
}

export interface DetalheInventario {
  inventario: Inventario
  itens: ItemInventario[]
  /** Com estoque na loja e ainda sem contagem. */
  naoContados: { produtoId: number; nome: string; codigo: string; sistema: number; local: Localizacao }[]
}

export async function listarInventarios(): Promise<Inventario[]> {
  return (await http.get<Inventario[]>('/inventarios')).data
}

export async function detalharInventario(id: number): Promise<DetalheInventario> {
  return (await http.get<DetalheInventario>(`/inventarios/${id}`)).data
}

export async function abrirInventario(categoria: string, observacao: string): Promise<number> {
  return (await http.post<{ id: number }>('/inventarios', { categoria, observacao })).data.id
}

/** Somando, é uma leitura do leitor; sem somar, é o total digitado. */
export async function contarProduto(
  id: number,
  produtoId: number,
  quantidade: number,
  somar: boolean,
): Promise<void> {
  await http.post(`/inventarios/${id}/contagens`, { produtoId, quantidade, somar })
}

export async function removerContagem(id: number, produtoId: number): Promise<void> {
  await http.delete(`/inventarios/${id}/itens/${produtoId}`)
}

export async function aplicarInventario(id: number): Promise<number> {
  return (await http.post<{ ajustados: number }>(`/inventarios/${id}/aplicar`)).data.ajustados
}

export async function cancelarInventario(id: number): Promise<void> {
  await http.post(`/inventarios/${id}/cancelar`)
}

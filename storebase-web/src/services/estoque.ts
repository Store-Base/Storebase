import type {
  EstoqueAtualizado,
  EstoqueMinimo,
  MovimentoEstoque,
  PosicaoEstoque,
} from '../types'
import { http } from './http'

export async function consultarEstoque(): Promise<PosicaoEstoque> {
  return (await http.get<PosicaoEstoque>('/estoque')).data
}

/** Soma a quantidade ao estoque atual. */
export async function registrarEntradaEstoque(
  movimento: MovimentoEstoque,
): Promise<EstoqueAtualizado> {
  return (await http.post<EstoqueAtualizado>('/estoque/entrada', movimento)).data
}

/** Troca o estoque atual pela quantidade informada. */
export async function ajustarEstoque(movimento: MovimentoEstoque): Promise<EstoqueAtualizado> {
  return (await http.post<EstoqueAtualizado>('/estoque/ajuste', movimento)).data
}

export async function buscarMinimos(produtoId: number): Promise<EstoqueMinimo> {
  return (await http.get<EstoqueMinimo>(`/estoque/${produtoId}/minimos`)).data
}

/** Mínimo nulo volta a loja para o padrão do produto. */
export async function salvarMinimos(
  produtoId: number,
  minimos: { lojaId: number; minimo: number | null }[],
): Promise<void> {
  await http.put(`/estoque/${produtoId}/minimos`, { minimos })
}

import type {
  EstoqueAtualizado,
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

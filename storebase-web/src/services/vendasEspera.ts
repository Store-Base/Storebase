import type { VendaEspera, VendaEsperaEntrada } from '../types'
import { http } from './http'

export async function listarEspera(): Promise<VendaEspera[]> {
  return (await http.get<VendaEspera[]>('/vendas/espera')).data
}

export async function buscarEspera(id: number): Promise<VendaEspera> {
  return (await http.get<VendaEspera>(`/vendas/espera/${id}`)).data
}

/** Sem id, cria; com id, atualiza a que foi retomada. */
export async function guardarEspera(venda: VendaEsperaEntrada, id?: number): Promise<void> {
  if (id === undefined) await http.post('/vendas/espera', venda)
  else await http.put(`/vendas/espera/${id}`, venda)
}

export async function descartarEspera(id: number, autorizacaoId?: number): Promise<void> {
  await http.delete(`/vendas/espera/${id}`, { params: { autorizacaoId } })
}

import type { MotivoPerda, Periodo, RelatorioVendasPerdidas } from '../types'
import { http } from './http'

export async function listarMotivosPerda(): Promise<MotivoPerda[]> {
  return (await http.get<MotivoPerda[]>('/motivos-perda')).data
}

export async function criarMotivoPerda(nome: string): Promise<MotivoPerda[]> {
  return (await http.post<MotivoPerda[]>('/motivos-perda', { nome, ativo: true })).data
}

export async function atualizarMotivoPerda({ id, ...motivo }: MotivoPerda): Promise<MotivoPerda[]> {
  return (await http.put<MotivoPerda[]>(`/motivos-perda/${id}`, motivo)).data
}

export async function marcarNaoFechou(
  orcamentoId: number,
  motivoId: number,
  observacao: string,
): Promise<void> {
  await http.post(`/orcamentos/${orcamentoId}/perder`, { motivoId, observacao })
}

export async function reabrirOrcamento(orcamentoId: number): Promise<void> {
  await http.post(`/orcamentos/${orcamentoId}/reabrir`)
}

export async function relatorioVendasPerdidas(periodo: Periodo): Promise<RelatorioVendasPerdidas> {
  return (await http.get<RelatorioVendasPerdidas>('/relatorios/vendas-perdidas', { params: periodo }))
    .data
}

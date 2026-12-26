import type { RegraRetencao } from '../types/retencao'
import { http } from './http'

export async function listarRegrasRetencao(): Promise<RegraRetencao[]> {
  return (await http.get<RegraRetencao[]>('/retencoes')).data
}

/** Sem id, cria a regra. */
export async function salvarRegraRetencao(regra: Omit<RegraRetencao, 'servico' | 'cliente'>): Promise<void> {
  if (regra.id) await http.put(`/retencoes/${regra.id}`, regra)
  else await http.post('/retencoes', regra)
}

export async function excluirRegraRetencao(id: number): Promise<void> {
  await http.delete(`/retencoes/${id}`)
}

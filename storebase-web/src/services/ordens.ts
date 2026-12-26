import type { EntregaOrdem, HistoricoOrdem, OrdemEntrada, OrdemServico, StatusOrdem, Tecnico } from '../types'
import { http } from './http'

export async function listarOrdens(): Promise<OrdemServico[]> {
  return (await http.get<OrdemServico[]>('/ordens-servico')).data
}

export async function listarTecnicos(): Promise<Tecnico[]> {
  return (await http.get<Tecnico[]>('/ordens-servico/tecnicos')).data
}

export async function abrirOrdem(ordem: OrdemEntrada): Promise<void> {
  await http.post('/ordens-servico', ordem)
}

export async function atualizarOrdem(id: number, ordem: OrdemEntrada): Promise<void> {
  await http.put(`/ordens-servico/${id}`, ordem)
}

export async function mudarStatusOrdem(id: number, status: StatusOrdem): Promise<void> {
  await http.patch(`/ordens-servico/${id}/status`, null, { params: { status } })
}

export async function entregarOrdem(id: number, entrega: EntregaOrdem): Promise<OrdemServico> {
  return (await http.post<OrdemServico>(`/ordens-servico/${id}/entrega`, entrega)).data
}

export async function historicoDaOrdem(id: number): Promise<HistoricoOrdem[]> {
  return (await http.get<HistoricoOrdem[]>(`/ordens-servico/${id}/historico`)).data
}

export async function responderOrdem(id: number, aprovado: boolean, por: string): Promise<void> {
  await http.post(`/ordens-servico/${id}/aprovacao`, { aprovado, por })
}

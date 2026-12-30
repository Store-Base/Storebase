import type { EntregaFrota, EntradaEntrega, EventoEntrega, PainelEntregas, VendaEntrega, ViagemEntrega } from '../types/entregaFrota'
import { http } from './http'

const rota = '/frota/entregas'
export async function painelEntregas(inicio: string, fim: string) {
  return (await http.get<PainelEntregas>(rota, { params: { inicio, fim } })).data
}
export async function viagensEntrega() {
  return (await http.get<ViagemEntrega[]>(rota + '/viagens')).data
}
export async function consultarVendaEntrega(id: number) {
  return (await http.get<VendaEntrega>(rota + '/venda/' + id)).data
}
export async function historicoEntrega(id: number) {
  return (await http.get<EventoEntrega[]>(rota + '/' + id + '/historico')).data
}
export async function salvarEntrega(e: EntradaEntrega, id?: number) {
  return (id === undefined ? await http.post<EntregaFrota>(rota, e) : await http.put<EntregaFrota>(rota + '/' + id, e)).data
}
export async function despacharEntrega(id: number, saidaId: number, revisao: number) {
  return (await http.post<EntregaFrota>(rota + '/' + id + '/despachar', { saidaId, revisao })).data
}
export async function registrarEventoEntrega(id: number, acao: 'concluir' | 'falhar' | 'cancelar', detalhe: string, revisao: number) {
  return (await http.post<EntregaFrota>(rota + '/' + id + '/' + acao, { detalhe, revisao })).data
}

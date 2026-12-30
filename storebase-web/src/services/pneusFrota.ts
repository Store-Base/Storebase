import type { EntradaPneu, EventoPneu, InspecaoPneu, InstalacaoPneu, PainelPneus, PneuFrota, RodizioPneu, VeiculoPneu } from '../types/pneuFrota'
import { http } from './http'

const rota = '/frota/pneus'
export async function painelPneus() { return (await http.get<PainelPneus>(rota)).data }
export async function opcoesPneus() { return (await http.get<VeiculoPneu[]>(rota + '/opcoes')).data }
export async function historicoPneu(id: number) { return (await http.get<EventoPneu[]>(rota + '/' + id + '/historico')).data }
export async function salvarPneu(entrada: EntradaPneu, id?: number) {
  return (await (id ? http.put<PneuFrota>(rota + '/' + id, entrada) : http.post<PneuFrota>(rota, entrada))).data
}
export async function inspecionarPneu(id: number, entrada: InspecaoPneu) {
  return (await http.post<PneuFrota>(rota + '/' + id + '/inspecao', entrada)).data
}
export async function instalarPneu(id: number, entrada: InstalacaoPneu) {
  return (await http.post<PneuFrota>(rota + '/' + id + '/instalar', entrada)).data
}
export async function retirarPneu(id: number, detalhe: string | null, revisao: number) {
  return (await http.post<PneuFrota>(rota + '/' + id + '/retirar', { detalhe, revisao })).data
}
export async function rodizioPneu(id: number, entrada: RodizioPneu) {
  return (await http.post<PneuFrota>(rota + '/' + id + '/rodizio', entrada)).data
}
export async function descartarPneu(id: number, motivo: string, revisao: number) {
  return (await http.post<PneuFrota>(rota + '/' + id + '/descartar', { motivo, revisao })).data
}

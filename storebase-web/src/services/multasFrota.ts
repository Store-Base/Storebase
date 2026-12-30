import type { AndamentoMulta, EntradaMulta, EventoMulta, MultaFrota, OpcoesMulta, PainelMultas } from '../types/multaFrota'
import { http } from './http'

const rota = '/frota/multas'
export async function opcoesMultas() {
  return (await http.get<OpcoesMulta>(rota + '/opcoes')).data
}
export async function painelMultas(veiculoId: string, inicio: string, fim: string) {
  return (await http.get<PainelMultas>(rota, { params: { veiculoId: veiculoId || undefined, inicio, fim } })).data
}
export async function salvarMulta(entrada: EntradaMulta, id?: number) {
  return (await (id ? http.put<MultaFrota>(rota + '/' + id, entrada) : http.post<MultaFrota>(rota, entrada))).data
}
export async function historicoMulta(id: number) {
  return (await http.get<EventoMulta[]>(rota + '/' + id + '/historico')).data
}
export async function andamentoMulta(id: number, entrada: AndamentoMulta) {
  return (await http.post<MultaFrota>(rota + '/' + id + '/andamento', entrada)).data
}

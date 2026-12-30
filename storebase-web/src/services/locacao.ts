import { http } from './http'
import type { AndamentoLocacao, ClienteLocacao, DisponibilidadeLocacao, EntradaItemLocacao, EntradaLocacao,
  EventoLocacao, ItemLocacao, Locacao, PainelLocacao } from '../types/locacao'

const rota = '/alugueis'
export async function itensLocacao() { return (await http.get<ItemLocacao[]>(rota + '/itens')).data }
export async function clientesLocacao() { return (await http.get<ClienteLocacao[]>(rota + '/clientes')).data }
export async function disponibilidadeLocacao(inicio: string, fim: string) {
  return (await http.get<DisponibilidadeLocacao[]>(rota + '/disponibilidade', { params: { inicio, fim } })).data
}
export async function salvarItemLocacao(entrada: EntradaItemLocacao, id?: number) {
  return (await (id ? http.put<ItemLocacao>(rota + '/itens/' + id, entrada) : http.post<ItemLocacao>(rota + '/itens', entrada))).data
}
export async function painelLocacao(inicio: string, fim: string) {
  return (await http.get<PainelLocacao>(rota, { params: { inicio, fim } })).data
}
export async function reservarLocacao(entrada: EntradaLocacao) {
  return (await http.post<Locacao>(rota, entrada)).data
}
export async function andamentoLocacao(id: number, entrada: AndamentoLocacao) {
  return (await http.post<Locacao>(rota + '/' + id + '/andamento', entrada)).data
}
export async function historicoLocacao(id: number) {
  return (await http.get<EventoLocacao[]>(rota + '/' + id + '/historico')).data
}

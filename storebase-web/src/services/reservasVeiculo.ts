import { http } from './http'
import type { EdicaoReserva, EntradaReserva, EventoReserva, OpcoesReserva, PainelReservas, ReservaVeiculo } from '../types/reservaVeiculo'

const rota = '/frota/reservas'
export async function opcoesReserva() { return (await http.get<OpcoesReserva>(rota + '/opcoes')).data }
export async function painelReservas(inicio: string, fim: string) {
  return (await http.get<PainelReservas>(rota, { params: { inicio, fim } })).data
}
export async function registrarReserva(e: EntradaReserva) { return (await http.post<ReservaVeiculo>(rota, e)).data }
export async function atualizarReserva(id: number, e: EdicaoReserva) {
  return (await http.put<ReservaVeiculo>(rota + '/' + id, e)).data
}
export async function historicoReserva(id: number) { return (await http.get<EventoReserva[]>(rota + '/' + id + '/historico')).data }
export async function cancelarReserva(id: number, motivo: string, revisao: number) {
  return (await http.post<ReservaVeiculo>(rota + '/' + id + '/cancelar', { motivo, revisao })).data
}

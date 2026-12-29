import type { EdicaoSaida, EntradaSaida, OpcoesSaida, PainelSaidas, RetornoSaida, SaidaVeiculo } from '../types/saidaVeiculo'
import { http } from './http'

const rota = '/frota/saidas'

export async function opcoesSaida() {
  return (await http.get<OpcoesSaida>(rota + '/opcoes')).data
}

export async function painelSaidas(veiculoId: string, inicio: string, fim: string) {
  return (await http.get<PainelSaidas>(rota, { params: { veiculoId: veiculoId || undefined, inicio, fim } })).data
}

export async function registrarSaida(entrada: EntradaSaida) {
  return (await http.post<SaidaVeiculo>(rota, entrada)).data
}

export async function atualizarSaida(id: number, entrada: EdicaoSaida) {
  return (await http.put<SaidaVeiculo>(rota + '/' + id, entrada)).data
}

export async function registrarRetorno(id: number, entrada: RetornoSaida) {
  return (await http.post<SaidaVeiculo>(rota + '/' + id + '/retorno', entrada)).data
}

export async function cancelarSaida(id: number, motivo: string, revisao: number) {
  return (await http.post<SaidaVeiculo>(rota + '/' + id + '/cancelar', { motivo, revisao })).data
}

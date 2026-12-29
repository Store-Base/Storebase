import type { DadosVeiculo, Veiculo } from '../types/veiculo'
import { http } from './http'

const rota = '/frota/veiculos'

export async function listarVeiculos() {
  return (await http.get<Veiculo[]>(rota)).data
}

export async function salvarVeiculo(dados: DadosVeiculo, anterior: Veiculo | null) {
  if (!anterior) return (await http.post<Veiculo>(rota, dados)).data
  return (await http.put<Veiculo>(rota + '/' + anterior.id, { ...dados, revisao: anterior.revisao })).data
}

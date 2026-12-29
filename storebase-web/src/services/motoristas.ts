import type { DadosMotorista, Motorista, ResumoMotorista } from '../types/motorista'
import { http } from './http'

const rota = '/frota/motoristas'

export async function listarMotoristas() {
  return (await http.get<ResumoMotorista[]>(rota)).data
}

export async function obterMotorista(id: number) {
  return (await http.get<Motorista>(rota + '/' + id)).data
}

export async function salvarMotorista(dados: DadosMotorista, anterior: Motorista | null) {
  if (!anterior) return (await http.post<Motorista>(rota, dados)).data
  return (await http.put<Motorista>(rota + '/' + anterior.id, { ...dados, revisao: anterior.revisao })).data
}

import type { EntradaManutencao, ManutencaoFrota, PainelManutencao, VeiculoManutencao } from '../types/manutencaoFrota'
import { http } from './http'

const rota = '/frota/manutencoes'

export async function opcoesManutencao() {
  return (await http.get<VeiculoManutencao[]>(rota + '/opcoes')).data
}

export async function painelManutencao(veiculoId: string, inicio: string, fim: string) {
  return (await http.get<PainelManutencao>(rota, { params: { veiculoId: veiculoId || undefined, inicio, fim } })).data
}

export async function salvarManutencao(entrada: EntradaManutencao, id?: number) {
  return (await (id ? http.put<ManutencaoFrota>(rota + '/' + id, entrada) : http.post<ManutencaoFrota>(rota, entrada))).data
}

export async function cancelarManutencao(id: number, motivo: string, revisao: number) {
  return (await http.post<ManutencaoFrota>(rota + '/' + id + '/cancelar', { motivo, revisao })).data
}

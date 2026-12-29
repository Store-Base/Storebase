import type { Abastecimento, DadosAbastecimento, HistoricoAbastecimento, OpcoesAbastecimento } from '../types/abastecimento'
import { http } from './http'

const rota = '/frota/abastecimentos'

export async function opcoesAbastecimento() {
  return (await http.get<OpcoesAbastecimento>(rota + '/opcoes')).data
}

export async function historicoAbastecimentos(veiculoId: number, inicio: string, fim: string) {
  return (await http.get<HistoricoAbastecimento>(rota, { params: { veiculoId, inicio, fim } })).data
}

export async function cadastrarAbastecimento(dados: DadosAbastecimento) {
  return (await http.post<Abastecimento>(rota, dados)).data
}

export async function cancelarAbastecimento(id: number, motivo: string) {
  return (await http.post<Abastecimento>(rota + '/' + id + '/cancelar', { motivo })).data
}

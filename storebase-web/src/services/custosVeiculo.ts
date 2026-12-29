import type { AvaliacaoFipe, CotacaoFipe, EntradaFipe, PainelCustosFrota, VeiculoCusto } from '../types/custoVeiculo'
import { http } from './http'

const rota = '/frota/custos'

export async function opcoesCustosFrota() {
  return (await http.get<VeiculoCusto[]>(rota + '/opcoes')).data
}

export async function painelCustosFrota(veiculoId: string, inicio: string, fim: string) {
  return (await http.get<PainelCustosFrota>(rota, { params: { veiculoId: veiculoId || undefined, inicio, fim } })).data
}

export async function consultarFipeBrasilApi(codigo: string, ano?: number | null) {
  return (await http.get<CotacaoFipe[]>(rota + '/fipe/consulta', { params: { codigo, ano: ano ?? undefined } })).data
}

export async function registrarAvaliacaoFipe(entrada: EntradaFipe) {
  return (await http.post<AvaliacaoFipe>(rota + '/fipe', entrada)).data
}

export async function cancelarAvaliacaoFipe(id: number, motivo: string, revisao: number) {
  return (await http.post<AvaliacaoFipe>(rota + '/fipe/' + id + '/cancelar', { motivo, revisao })).data
}

import { http } from './http'
import type { AtendimentoOficina, EntradaAtendimentoOficina, EntradaVeiculoOficina, PainelOficina, VeiculoOficina } from '../types/oficina'
const rota = '/oficina'
export async function listarVeiculosOficina() { return (await http.get<VeiculoOficina[]>(rota + '/veiculos')).data }
export async function clientesOficina() { return (await http.get<{ id: number; nome: string }[]>(rota + '/clientes')).data }
export async function tecnicosOficina() { return (await http.get<{ id: number; nome: string }[]>(rota + '/tecnicos')).data }
export async function salvarVeiculoOficina(entrada: EntradaVeiculoOficina, id?: number) {
  return (await (id ? http.put<VeiculoOficina>(rota + '/veiculos/' + id, entrada) : http.post<VeiculoOficina>(rota + '/veiculos', entrada))).data
}
export async function painelOficina(inicio: string, fim: string) {
  return (await http.get<PainelOficina>(rota, { params: { inicio, fim } })).data
}
export async function receberVeiculo(entrada: EntradaAtendimentoOficina) {
  return (await http.post<AtendimentoOficina>(rota + '/atendimentos', entrada)).data
}
export async function historicoOficina(id: number) {
  return (await http.get<AtendimentoOficina[]>(rota + '/veiculos/' + id + '/historico')).data
}

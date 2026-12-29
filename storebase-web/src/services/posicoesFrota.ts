import type { EntradaPosicao, PosicaoFrota, VeiculoMapa } from '../types/posicaoFrota'
import { http } from './http'

const rota = '/frota/mapa'
export async function listarMapaFrota() {
  return (await http.get<VeiculoMapa[]>(rota)).data
}
export async function malhaFrota() {
  return (await http.get<{ geojson: string }>(rota + '/malha', { erroNaTela: true })).data.geojson
}
export async function historicoPosicoes(id: number) {
  return (await http.get<PosicaoFrota[]>(rota + '/historico/' + id)).data
}
export async function registrarPosicao(entrada: EntradaPosicao) {
  return (await http.post<PosicaoFrota>(rota + '/posicoes', entrada)).data
}
export async function cancelarPosicao(id: number, motivo: string) {
  return (await http.post<PosicaoFrota>(rota + '/posicoes/' + id + '/cancelar', { motivo })).data
}

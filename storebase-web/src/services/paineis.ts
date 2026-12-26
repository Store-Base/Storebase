import type { Periodo } from '../types'
import type {
  Expectativas,
  Indice,
  Livro,
  LucroCliente,
  MotivoDevolucao,
  NomeIndice,
  PainelTv,
  Regiao,
  RelatorioDevolucoes,
} from '../types/paineis'
import { http } from './http'

export async function buscarPainelTv(): Promise<PainelTv> {
  // Atualiza sozinho: uma falha de um minuto não pode encher a TV de avisos.
  return (await http.get<PainelTv>('/painel-tv', { erroNaTela: true })).data
}

export async function listarRegioes(periodo: Periodo): Promise<Regiao[]> {
  return (await http.get<Regiao[]>('/mapa-clientes', { params: periodo })).data
}

export async function buscarMalha(): Promise<string> {
  return (await http.get<{ geojson: string }>('/mapa-clientes/malha', { erroNaTela: true })).data.geojson
}

export async function listarLucroClientes(periodo: Periodo): Promise<LucroCliente[]> {
  return (await http.get<LucroCliente[]>('/lucro-clientes', { params: periodo })).data
}

export async function listarMotivosDevolucao(): Promise<MotivoDevolucao[]> {
  return (await http.get<MotivoDevolucao[]>('/motivos-devolucao')).data
}

export async function incluirMotivoDevolucao(nome: string): Promise<MotivoDevolucao[]> {
  return (await http.post<MotivoDevolucao[]>('/motivos-devolucao', { nome })).data
}

export async function atualizarMotivoDevolucao(motivo: MotivoDevolucao): Promise<MotivoDevolucao[]> {
  return (await http.put<MotivoDevolucao[]>(`/motivos-devolucao/${motivo.id}`, motivo)).data
}

export async function relatorioDevolucoes(periodo: Periodo): Promise<RelatorioDevolucoes> {
  return (await http.get<RelatorioDevolucoes>('/motivos-devolucao/relatorio', { params: periodo })).data
}

export async function consultarIsbn(isbn: string): Promise<Livro> {
  return (await http.get<Livro>(`/consultas/isbn/${encodeURIComponent(isbn)}`)).data
}

export async function consultarDdd(ddd: string): Promise<string> {
  return (await http.get<{ uf: string }>(`/consultas/ddd/${ddd}`, { erroNaTela: true })).data.uf
}

export async function buscarExpectativas(agora = false): Promise<Expectativas> {
  return (await http.get<Expectativas>('/expectativas', { params: { agora } })).data
}

export async function buscarIndice(nome: NomeIndice): Promise<Indice> {
  return (await http.get<Indice>(`/indices/${nome}`)).data
}

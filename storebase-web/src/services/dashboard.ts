import type {
  PainelTributos,
  Periodo,
  PontoGrafico,
  ResumoAdministrador,
  ResumoEstoque,
  ResumoVendedor,
  VendaResumo,
} from '../types'
import { http } from './http'

// As rotas do vendedor usam o id que está no token e recusam os outros perfis.

export async function buscarResumoAdministrador(): Promise<ResumoAdministrador> {
  return (await http.get<ResumoAdministrador>('/dashboard/stats')).data
}

export async function listarGraficoVendas(): Promise<PontoGrafico[]> {
  return (await http.get<PontoGrafico[]>('/dashboard/grafico')).data
}

export async function listarUltimasVendas(): Promise<VendaResumo[]> {
  return (await http.get<VendaResumo[]>('/dashboard/ultimas-vendas')).data
}

export async function buscarPainelTributos(periodo: Periodo): Promise<PainelTributos> {
  return (await http.get<PainelTributos>('/dashboard/tributos', { params: periodo })).data
}

export async function buscarResumoVendedor(): Promise<ResumoVendedor> {
  return (await http.get<ResumoVendedor>('/dashboard/stats-vendedor')).data
}

export async function listarGraficoVendedor(): Promise<PontoGrafico[]> {
  return (await http.get<PontoGrafico[]>('/dashboard/grafico-vendedor')).data
}

export async function listarMinhasVendas(): Promise<VendaResumo[]> {
  return (await http.get<VendaResumo[]>('/dashboard/minhas-vendas')).data
}

export async function buscarResumoEstoque(): Promise<ResumoEstoque> {
  return (await http.get<ResumoEstoque>('/dashboard/stats-estoque')).data
}

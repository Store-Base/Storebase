import type {
  PainelTributos,
  Periodo,
  ResumoAdministrador,
  ResumoEstoque,
  ResumoVendedor,
  VendaResumo,
  VendasPeriodo,
} from '../types'
import { http } from './http'

// As rotas do vendedor usam o id que está no token e recusam os outros perfis.

export async function buscarResumoAdministrador(): Promise<ResumoAdministrador> {
  return (await http.get<ResumoAdministrador>('/dashboard/stats')).data
}

/** As da loja, para o administrador, e só as próprias, para o vendedor. */
export async function buscarVendasPeriodo(periodo: Periodo): Promise<VendasPeriodo> {
  return (await http.get<VendasPeriodo>('/dashboard/vendas-periodo', { params: periodo })).data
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

export async function listarMinhasVendas(): Promise<VendaResumo[]> {
  return (await http.get<VendaResumo[]>('/dashboard/minhas-vendas')).data
}

export async function buscarResumoEstoque(): Promise<ResumoEstoque> {
  return (await http.get<ResumoEstoque>('/dashboard/stats-estoque')).data
}

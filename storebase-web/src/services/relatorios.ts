import type {
  ClienteCompras,
  CurvaAbc,
  FaturamentoMes,
  Periodo,
  ProdutoMaisVendido,
  ProdutoVendidoPeriodo,
  RelatorioEstoqueItem,
  RelatorioVendas,
} from '../types'
import { http } from './http'

export async function relatorioVendas(periodo: Periodo): Promise<RelatorioVendas> {
  return (await http.get<RelatorioVendas>('/relatorios/vendas', { params: periodo })).data
}

export async function relatorioEstoque(): Promise<RelatorioEstoqueItem[]> {
  return (await http.get<RelatorioEstoqueItem[]>('/relatorios/estoque')).data
}

export async function relatorioFaturamento(ano: number): Promise<FaturamentoMes[]> {
  return (await http.get<FaturamentoMes[]>('/relatorios/faturamento', { params: { ano } })).data
}

export async function relatorioProdutos(periodo: Periodo): Promise<ProdutoVendidoPeriodo[]> {
  return (await http.get<ProdutoVendidoPeriodo[]>('/relatorios/produtos', { params: periodo })).data
}

export async function relatorioClientes(periodo: Periodo): Promise<ClienteCompras[]> {
  return (await http.get<ClienteCompras[]>('/relatorios/clientes', { params: periodo })).data
}

export async function relatorioCurvaAbc(periodo: Periodo): Promise<CurvaAbc> {
  return (await http.get<CurvaAbc>('/relatorios/curva-abc', { params: periodo })).data
}

export async function relatorioMaisVendidos(periodo: Periodo): Promise<ProdutoMaisVendido[]> {
  return (
    await http.get<ProdutoMaisVendido[]>('/relatorios/produtos-mais-vendidos', {
      params: periodo,
    })
  ).data
}

import type {
  ClienteCompras,
  Comparativo,
  CurvaAbc,
  FaturamentoMes,
  Kardex,
  MovimentacaoProduto,
  Periodo,
  ProdutoMaisVendido,
  ProdutoVendidoPeriodo,
  RelatorioCaixa,
  RelatorioEstoqueItem,
  RelatorioServicos,
  RelatorioVendas,
} from '../types'
import { http } from './http'

export async function relatorioVendas(periodo: Periodo): Promise<RelatorioVendas> {
  return (await http.get<RelatorioVendas>('/relatorios/vendas', { params: periodo })).data
}

export async function relatorioEstoque(): Promise<RelatorioEstoqueItem[]> {
  return (await http.get<RelatorioEstoqueItem[]>('/relatorios/estoque')).data
}

export async function relatorioKardex(produtoId: number, periodo: Periodo): Promise<Kardex> {
  return (await http.get<Kardex>('/relatorios/kardex', { params: { produtoId, ...periodo } })).data
}

export async function relatorioMovimentacao(periodo: Periodo): Promise<MovimentacaoProduto[]> {
  return (
    await http.get<MovimentacaoProduto[]>('/relatorios/movimentacao-estoque', { params: periodo })
  ).data
}

export async function relatorioCaixa(periodo: Periodo): Promise<RelatorioCaixa> {
  return (await http.get<RelatorioCaixa>('/relatorios/caixa', { params: periodo })).data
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

/** Sem empresas escolhidas, vêm todas as que a pessoa acessa. */
export async function relatorioComparativo(
  periodo: Periodo,
  empresas: number[],
): Promise<Comparativo> {
  return (
    await http.get<Comparativo>('/relatorios/comparativo', {
      params: { ...periodo, empresas: empresas.join(',') || undefined },
    })
  ).data
}

export async function relatorioServicos(periodo: Periodo): Promise<RelatorioServicos> {
  return (await http.get<RelatorioServicos>('/relatorios/servicos', { params: periodo })).data
}

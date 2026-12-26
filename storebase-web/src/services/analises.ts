import type {
  CalendarioFinanceiro,
  Horario,
  ItemValorEstoque,
  NotaFornecedor,
  Previsao,
  Retrospectiva,
  VendaDoNumero,
} from '../types/analise'
import type { Periodo } from '../types'
import { http } from './http'

/** De qual tela veio o número: é o que diz quem pode ver as vendas dele. */
export type OrigemNumero =
  | 'DASHBOARD'
  | 'VENDAS'
  | 'FATURAMENTO'
  | 'CLIENTES'
  | 'PRODUTOS'
  | 'MAIS_VENDIDOS'
  | 'CURVA_ABC'
  | 'HORARIOS'
  | 'RETROSPECTIVA'

export interface FiltroNumero {
  documento?: string
  produtoId?: number
  vendedorId?: number
  forma?: string
  dia?: number
  hora?: number
}

export async function explicarNumero(
  origem: OrigemNumero,
  periodo: Periodo,
  filtro: FiltroNumero = {},
): Promise<VendaDoNumero[]> {
  return (
    await http.get<VendaDoNumero[]>('/relatorios/explicacao', {
      params: { origem, ...periodo, ...filtro },
    })
  ).data
}

export async function preverFalta(periodo: number, cobertura: number, prazo: number): Promise<Previsao[]> {
  return (await http.get<Previsao[]>('/previsao-falta', { params: { periodo, cobertura, prazo } })).data
}

export async function gravarPrazoFornecedor(fornecedorId: number, dias: number | null): Promise<void> {
  await http.put(`/previsao-falta/fornecedores/${fornecedorId}/prazo`, { dias })
}

export async function mapaDeHorarios(periodo: Periodo): Promise<Horario[]> {
  return (await http.get<Horario[]>('/relatorios/horarios', { params: periodo })).data
}

export async function retrospectiva(ano: number): Promise<Retrospectiva> {
  return (await http.get<Retrospectiva>('/relatorios/retrospectiva', { params: { ano } })).data
}

export async function calendarioFinanceiro(mes: string): Promise<CalendarioFinanceiro> {
  return (await http.get<CalendarioFinanceiro>('/calendario-financeiro', { params: { mes } })).data
}

export async function notasDosFornecedores(periodo: Periodo): Promise<NotaFornecedor[]> {
  return (await http.get<NotaFornecedor[]>('/notas-fornecedor', { params: periodo })).data
}

export async function valorDoEstoque(): Promise<ItemValorEstoque[]> {
  return (await http.get<ItemValorEstoque[]>('/dashboard/valor-estoque')).data
}

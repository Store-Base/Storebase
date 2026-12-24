import type {
  BaseDre,
  Classificacao,
  ContaPlano,
  ContaPlanoEntrada,
  DespesaFixa,
  DespesaFixaEntrada,
  Dre,
  FormulaDre,
  LancamentoDre,
  TiposAutomaticos,
} from '../types/plano'
import { http } from './http'

export async function listarPlano(): Promise<ContaPlano[]> {
  return (await http.get<ContaPlano[]>('/plano-contas')).data
}

export async function salvarConta(conta: ContaPlanoEntrada, id?: number): Promise<void> {
  if (id === undefined) await http.post('/plano-contas', conta)
  else await http.put(`/plano-contas/${id}`, conta)
}

export async function excluirConta(id: number): Promise<void> {
  await http.delete(`/plano-contas/${id}`)
}

export async function buscarAutomaticos(): Promise<TiposAutomaticos> {
  return (await http.get<TiposAutomaticos>('/plano-contas/automaticos')).data
}

export async function salvarAutomaticos(automaticos: TiposAutomaticos): Promise<void> {
  await http.put('/plano-contas/automaticos', automaticos)
}

export async function listarFormulas(): Promise<FormulaDre[]> {
  return (await http.get<FormulaDre[]>('/plano-contas/linhas')).data
}

export async function salvarFormulas(formulas: FormulaDre[]): Promise<void> {
  await http.put('/plano-contas/linhas', formulas)
}

/** Onde fica o tipo de um lançamento já gravado. */
export type AlvoClassificacao = 'vendas' | 'contas-pagar' | 'contas-receber'

export async function buscarClassificacao(alvo: AlvoClassificacao, id: number) {
  return (await http.get<Classificacao>(`/${alvo}/${id}/classificacao`)).data
}

export async function salvarClassificacao(
  alvo: AlvoClassificacao,
  id: number,
  classificacao: Classificacao,
): Promise<void> {
  await http.put(`/${alvo}/${id}/classificacao`, classificacao)
}

export async function buscarDre(de: string, ate: string, base: BaseDre): Promise<Dre> {
  return (await http.get<Dre>('/dre', { params: { de, ate, base } })).data
}

export async function detalharDre(contaId: number, mes: string, base: BaseDre) {
  return (await http.get<LancamentoDre[]>('/dre/lancamentos', { params: { contaId, mes, base } }))
    .data
}

export async function listarDespesasFixas(): Promise<DespesaFixa[]> {
  return (await http.get<DespesaFixa[]>('/despesas-fixas')).data
}

export async function salvarDespesaFixa(despesa: DespesaFixaEntrada, id?: number): Promise<void> {
  if (id === undefined) await http.post('/despesas-fixas', despesa)
  else await http.put(`/despesas-fixas/${id}`, despesa)
}

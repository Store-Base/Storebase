import type { Comissao, Periodo, RegrasComissao } from '../types'
import { http } from './http'

export async function listarComissoes({ dataInicio, dataFim }: Periodo): Promise<Comissao[]> {
  return (await http.get<Comissao[]>('/comissoes', { params: { de: dataInicio, ate: dataFim } })).data
}

/** Devolve quantas contas a pagar saíram: uma por profissional. */
export async function pagarComissoes(ids: number[], vencimento: string): Promise<number> {
  return (await http.post<{ contas: number }>('/comissoes/pagar', { ids, vencimento })).data.contas
}

export async function cancelarComissao(id: number, motivo: string): Promise<void> {
  await http.post(`/comissoes/${id}/cancelar`, { motivo })
}

export async function regrasDeComissao(): Promise<RegrasComissao> {
  return (await http.get<RegrasComissao>('/comissoes/regras')).data
}

export async function salvarRegrasDeComissao(regras: RegrasComissao): Promise<void> {
  await http.put('/comissoes/regras', regras)
}

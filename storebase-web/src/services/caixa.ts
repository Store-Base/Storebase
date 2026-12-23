import type { Caixa } from '../types'
import { http } from './http'

export async function buscarCaixaAberto(): Promise<{ caixa: Caixa | null }> {
  return (await http.get<{ caixa: Caixa | null }>('/caixa')).data
}

/** Liberada para quem vende, mesmo sem a tela de caixa. */
export async function temCaixaAberto(): Promise<boolean> {
  return (await http.get<{ aberto: boolean }>('/caixa/situacao')).data.aberto
}

export async function buscarCaixa(id: number): Promise<Caixa> {
  return (await http.get<Caixa>(`/caixa/${id}`)).data
}

export async function abrirCaixa(valor: number): Promise<void> {
  await http.post('/caixa/abrir', { valor })
}

/** O valor vai positivo nos dois tipos. */
export async function movimentarCaixa(movimento: {
  tipo: 'REFORCO' | 'RETIRADA'
  valor: number
  motivo: string
}): Promise<void> {
  await http.post('/caixa/movimentos', movimento)
}

export async function fecharCaixa(valorContado: number, observacao: string): Promise<Caixa> {
  return (await http.post<Caixa>('/caixa/fechar', { valorContado, observacao })).data
}

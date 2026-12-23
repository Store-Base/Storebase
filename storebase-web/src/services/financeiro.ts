import type { Baixa, BaixaEntrada, ContaPagar, ContaReceber, Fatura, LancamentoEntrada } from '../types'
import { http } from './http'

export async function listarContasReceber(): Promise<ContaReceber[]> {
  return (await http.get<ContaReceber[]>('/contas-receber')).data
}

export async function lancarDebito(debito: LancamentoEntrada & { clienteId: number }) {
  await http.post('/contas-receber', debito)
}

export async function listarContasPagar(): Promise<ContaPagar[]> {
  return (await http.get<ContaPagar[]>('/contas-pagar')).data
}

export async function cadastrarContaPagar(
  conta: LancamentoEntrada & { fornecedorId: number | null },
) {
  await http.post('/contas-pagar', conta)
}

/** As duas pontas têm as mesmas rotas de baixa. */
export type Lado = 'receber' | 'pagar'

export async function cancelarConta(lado: Lado, id: number): Promise<void> {
  await http.post(`/contas-${lado}/${id}/cancelar`)
}

export async function listarBaixas(lado: Lado, id: number): Promise<Baixa[]> {
  return (await http.get<Baixa[]>(`/contas-${lado}/${id}/baixas`)).data
}

export async function darBaixa(lado: Lado, baixa: BaixaEntrada): Promise<void> {
  await http.post(`/contas-${lado}/baixas`, baixa)
}

export async function estornarBaixa(lado: Lado, id: number): Promise<void> {
  await http.post(`/contas-${lado}/baixas/${id}/estornar`)
}

export async function listarFaturas(): Promise<Fatura[]> {
  return (await http.get<Fatura[]>('/faturas')).data
}

export async function gerarFatura(fatura: {
  clienteId: number
  contas: number[]
  vencimento: string
  observacao: string | null
}): Promise<{ id: number }> {
  return (await http.post<{ id: number }>('/faturas', fatura)).data
}

export async function gerarFaturasEmLote(lote: {
  ate: string
  vencimento: string
}): Promise<{ faturas: number }> {
  return (await http.post<{ faturas: number }>('/faturas/lote', lote)).data
}

export async function cancelarFatura(id: number): Promise<void> {
  await http.post(`/faturas/${id}/cancelar`)
}

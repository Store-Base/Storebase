import type { FormaPagamento, FormaPagamentoEntrada } from '../types'
import { http } from './http'

/** Traz também as desativadas, que continuam nas vendas antigas. */
export async function listarFormasPagamento(): Promise<FormaPagamento[]> {
  return (await http.get<FormaPagamento[]>('/formas-pagamento')).data
}

export async function cadastrarFormaPagamento(forma: FormaPagamentoEntrada): Promise<void> {
  await http.post('/formas-pagamento', forma)
}

/** Campo não enviado continua como está. */
export async function atualizarFormaPagamento(
  codigo: string,
  forma: FormaPagamentoEntrada,
): Promise<void> {
  await http.put(`/formas-pagamento/${encodeURIComponent(codigo)}`, forma)
}

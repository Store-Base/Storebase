import type {
  Comprovante,
  EventoVenda,
  FiltroVendas,
  ListaVendas,
  RegistroCriado,
  TributosVenda,
  Venda,
  VendaEntrada,
} from '../types'
import { http } from './http'

export async function listarVendas(filtro: FiltroVendas = {}): Promise<ListaVendas> {
  return (await http.get<ListaVendas>('/vendas', { params: filtro })).data
}

export async function buscarVenda(id: number): Promise<Venda> {
  return (await http.get<Venda>(`/vendas/${id}`)).data
}

export async function buscarTributosVenda(id: number): Promise<TributosVenda> {
  return (await http.get<TributosVenda>(`/vendas/${id}/tributos`)).data
}

export async function buscarLinhaDoTempo(id: number): Promise<EventoVenda[]> {
  return (await http.get<EventoVenda[]>(`/vendas/${id}/linha-do-tempo`)).data
}

export async function listarVendasDoCliente(clienteId: number): Promise<Venda[]> {
  return (await http.get<Venda[]>(`/vendas/cliente/${clienteId}`)).data
}

export async function registrarVenda(venda: VendaEntrada): Promise<RegistroCriado> {
  return (await http.post<RegistroCriado>('/vendas', venda)).data
}

/** O administrador, ou quem vende com a senha do gerente. Os itens voltam ao estoque, e a venda continua na lista. */
export async function cancelarVenda(
  id: number,
  cancelamento: { motivo: string; formaDevolucao?: string; autorizacaoId?: number },
): Promise<void> {
  await http.post(`/vendas/${id}/cancelar`, cancelamento)
}

export async function buscarComprovante(id: number): Promise<Comprovante> {
  return (await http.get<Comprovante>(`/vendas/${id}/comprovante`)).data
}

export interface PrecoPago {
  produtoId: number
  vendaId: number
  data: string
  quantidade: number
  preco: number
}

export async function listarPrecosPagos(clienteId: number, produtos: number[]): Promise<PrecoPago[]> {
  return (await http.get<PrecoPago[]>(`/vendas/cliente/${clienteId}/precos`, { params: { produtos: produtos.join(',') } })).data
}

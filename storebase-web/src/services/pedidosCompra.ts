import type { PedidoCompra, PedidoCompraEntrada, SugestaoCompra } from '../types'
import { http } from './http'

export async function listarPedidosCompra(): Promise<PedidoCompra[]> {
  return (await http.get<PedidoCompra[]>('/pedidos-compra')).data
}

export async function listarSugestoes(): Promise<SugestaoCompra[]> {
  return (await http.get<SugestaoCompra[]>('/pedidos-compra/sugestoes')).data
}

export async function registrarPedidoCompra(pedido: PedidoCompraEntrada): Promise<{ id: number }> {
  return (await http.post<{ id: number }>('/pedidos-compra', pedido)).data
}

export async function cancelarPedidoCompra(id: number): Promise<void> {
  await http.post(`/pedidos-compra/${id}/cancelar`)
}

import type { TomEtiqueta } from '../components/ui'
import type { StatusPedidoCompra, SugestaoCompra } from '../types'

export const NOME_STATUS_PEDIDO: Record<StatusPedidoCompra, { texto: string; tom: TomEtiqueta }> = {
  ABERTO: { texto: 'Em aberto', tom: 'info' },
  RECEBIDO: { texto: 'Recebido', tom: 'sucesso' },
  CANCELADO: { texto: 'Cancelado', tom: 'neutro' },
}

/** Quanto falta para o estoque chegar a tantas vezes o mínimo, descontando o que já foi pedido. */
export function quantidadeSugerida(
  { quantidade, estoqueMinimo, jaPedido }: SugestaoCompra,
  vezes: number,
): number {
  return Math.max(Math.ceil(estoqueMinimo * vezes) - quantidade - jaPedido, 0)
}

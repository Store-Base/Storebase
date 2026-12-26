import type { MovimentoCredito } from '../types'
import { formatarCodigo } from './formatadores'

export function origemCredito({ tipo, valor, vendaId, devolucaoId, observacao }: MovimentoCredito): string {
  if (tipo === 'VENDA') return `Usado no pedido de venda ${formatarCodigo(vendaId ?? 0)}`
  if (tipo === 'CANCELAMENTO') return `Pedido de venda ${formatarCodigo(vendaId ?? 0)} cancelado`
  if (tipo === 'INDICACAO') return observacao ?? 'Indicação de cliente'
  if (tipo === 'ADIANTAMENTO') return 'Adiantamento recebido'
  if (tipo === 'SALDO_DEVOLVIDO') return 'Saldo devolvido ao cliente'
  if (tipo === 'DEVOLUCAO') return `Devolução ${formatarCodigo(devolucaoId ?? 0)}`
  return (valor > 0 ? 'Crédito gerado' : 'Crédito retirado') + (observacao ? `: ${observacao}` : '')
}

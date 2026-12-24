import type { MovimentoCredito } from '../types'
import { formatarCodigo } from './formatadores'

export function origemCredito({ tipo, valor, vendaId, devolucaoId, observacao }: MovimentoCredito): string {
  if (tipo === 'VENDA') return `Usado na venda ${formatarCodigo(vendaId ?? 0)}`
  if (tipo === 'CANCELAMENTO') return `Venda ${formatarCodigo(vendaId ?? 0)} cancelada`
  if (tipo === 'DEVOLUCAO') return `Devolução ${formatarCodigo(devolucaoId ?? 0)}`
  return (valor > 0 ? 'Crédito gerado' : 'Crédito retirado') + (observacao ? `: ${observacao}` : '')
}

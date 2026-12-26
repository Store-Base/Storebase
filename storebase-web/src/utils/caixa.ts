import type { Caixa, MovimentoCaixa, TipoMovimentoCaixa } from '../types'
import { formatarCodigo, formatarMoeda } from './formatadores'

export const NOME_MOVIMENTO_CAIXA: Record<TipoMovimentoCaixa, string> = {
  VENDA: 'Pedido de venda',
  CANCELAMENTO: 'Cancelamento',
  DEVOLUCAO: 'Devolução',
  REFORCO: 'Reforço',
  RETIRADA: 'Retirada',
  RECEBIMENTO: 'Recebimento',
  PAGAMENTO: 'Pagamento',
}

/** "Devolução 000004", "Retirada: depósito no banco". */
export function descreverMovimento({ tipo, vendaId, devolucaoId, motivo }: MovimentoCaixa): string {
  const numero = tipo === 'DEVOLUCAO' ? devolucaoId : vendaId
  return (
    NOME_MOVIMENTO_CAIXA[tipo] +
    (numero ? ` ${formatarCodigo(numero)}` : '') +
    (motivo ? `: ${motivo}` : '')
  )
}

/** A conta do dinheiro que deveria estar na gaveta. */
export function linhasDaGaveta(caixa: Caixa): { nome: string; valor: number }[] {
  return [
    { nome: 'Abertura', valor: caixa.valorAbertura },
    { nome: 'Vendas em dinheiro', valor: caixa.vendasDinheiro },
    { nome: 'Contas recebidas em dinheiro', valor: caixa.recebimentos },
    { nome: 'Contas pagas em dinheiro', valor: 0 - caixa.pagamentos },
    { nome: 'Reforços', valor: caixa.reforcos },
    { nome: 'Retiradas', valor: 0 - caixa.retiradas },
    { nome: 'Devoluções e cancelamentos em dinheiro', valor: 0 - caixa.devolucoes },
  ]
}

export function textoDiferenca(diferenca: number): string {
  if (diferenca === 0) return 'Sem diferença'
  return `${diferenca > 0 ? 'Sobra' : 'Falta'} de ${formatarMoeda(Math.abs(diferenca))}`
}

export function tomDiferenca(diferenca: number): 'sucesso' | 'aviso' | 'erro' {
  if (diferenca === 0) return 'sucesso'
  return diferenca > 0 ? 'aviso' : 'erro'
}

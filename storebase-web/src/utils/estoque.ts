import type { MovimentoKardex, SituacaoEstoque, TipoMovimentoEstoque } from '../types'
import { formatarCodigo } from './formatadores'

export const NOME_SITUACAO: Record<SituacaoEstoque, string> = {
  OK: 'OK',
  BAIXO: 'Baixo',
  CRITICO: 'Crítico',
}

const NOME_MOVIMENTO: Record<TipoMovimentoEstoque, string> = {
  INICIAL: 'Saldo inicial do histórico',
  CADASTRO: 'Cadastro do produto',
  EDICAO: 'Edição do produto',
  ENTRADA: 'Entrada',
  ENTRADA_NOTA: 'Entrada por nota',
  AJUSTE: 'Ajuste',
  VENDA: 'Pedido de venda',
  CANCELAMENTO: 'Cancelamento do pedido de venda',
  DEVOLUCAO: 'Devolução',
  TRANSFERENCIA: 'Transferência',
  DEVOLUCAO_FORNECEDOR: 'Devolução ao fornecedor',
  PRODUCAO: 'Produção',
  PERDA: 'Perda',
  ASSINATURA: 'Assinatura (caixa do mês)',
}

/** "Venda 000012", "Entrada por nota 1234", "Ajuste: quebra". */
export function descreverMovimentoEstoque(movimento: MovimentoKardex): string {
  const { tipo, vendaId, devolucaoId, documento, motivo } = movimento
  const id = tipo === 'DEVOLUCAO' ? devolucaoId : vendaId
  const numero = id ? formatarCodigo(id) : documento
  return NOME_MOVIMENTO[tipo] + (numero ? ` ${numero}` : '') + (motivo ? `: ${motivo}` : '')
}

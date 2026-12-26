import { useState } from 'react'
import type { PagamentoVenda } from '../types'

export const DINHEIRO = 'DINHEIRO'

interface Parte {
  forma: string
  valor: string
}

const centavos = (valor: number) => Math.round(valor * 100)

/** Venda paga em mais de uma forma, e o troco do que o cliente deu em dinheiro. */
export function useDivisao(
  /** O que há para pagar, já sem o crédito. */
  aCobrar: number,
  /** A forma escolhida, quando não está dividida. */
  forma: string,
  parcelas: number,
) {
  const [partes, setPartes] = useState<Parte[]>()
  const [recebido, setRecebido] = useState('')

  const pagamentos: PagamentoVenda[] = (partes ?? []).map((parte) => ({
    formaPagamento: parte.forma,
    valor: centavos(Number(parte.valor)) / 100,
  }))
  const falta = (centavos(aCobrar) - pagamentos.reduce((soma, p) => soma + centavos(p.valor), 0)) / 100
  const emDinheiro = partes
    ? (pagamentos.find((p) => p.formaPagamento === DINHEIRO)?.valor ?? 0)
    : forma === DINHEIRO && parcelas === 1
      ? aCobrar
      : 0
  const valorRecebido = emDinheiro > 0 && recebido !== '' ? centavos(Number(recebido)) / 100 : undefined

  let erro: string | undefined
  if (partes) {
    if (pagamentos.some((p) => p.valor <= 0)) erro = 'Informe o valor de cada forma.'
    else if (new Set(pagamentos.map((p) => p.formaPagamento)).size !== pagamentos.length)
      erro = 'A mesma forma aparece duas vezes.'
    else if (falta !== 0) erro = 'A soma das formas não fecha o valor do pedido de venda.'
  }
  const erroRecebido =
    valorRecebido !== undefined && valorRecebido < emDinheiro
      ? 'O valor recebido é menor que o pago em dinheiro.'
      : undefined

  return {
    partes,
    setPartes,
    recebido,
    setRecebido,
    pagamentos: partes ? pagamentos : undefined,
    falta,
    emDinheiro,
    valorRecebido,
    troco:
      valorRecebido !== undefined && !erroRecebido
        ? (centavos(valorRecebido) - centavos(emDinheiro)) / 100
        : undefined,
    erro,
    erroRecebido,
  }
}

export type Divisao = ReturnType<typeof useDivisao>

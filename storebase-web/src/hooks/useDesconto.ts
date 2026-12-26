import { valorVezes } from '../utils/quantidade'
import { useState } from 'react'
import { erroDescontoItem, erroDescontoTotal, type RegrasVenda } from '../utils/desconto'
import { descontoPercentual } from '../utils/pagamento'
import { type ItemCarrinho, totalNoCarrinho } from './useCarrinho'

/** Desconto da venda ou do orçamento, no total ou em cada item, com as regras do servidor. */
export function useDesconto(
  itens: ItemCarrinho[],
  subtotal: number,
  { descontoPorItem, limites }: RegrasVenda,
  inicial = 0,
  /** O que estava digitado numa venda retomada. */
  rascunho?: { desconto: string; descontoEmPercentual: boolean },
) {
  const [emPercentual, setEmPercentual] = useState(rascunho?.descontoEmPercentual ?? false)
  const [digitado, setDigitado] = useState(rascunho?.desconto ?? (inicial ? String(inicial) : ''))

  // Em centavos, para a soma não acumular erro de arredondamento.
  const nosItens =
    itens.reduce(
      (soma, item) =>
        soma + Math.round((valorVezes(item.precoUnitario, item.quantidade) - totalNoCarrinho(item)) * 100),
      0,
    ) / 100
  const noTotal = emPercentual
    ? descontoPercentual(subtotal, Number(digitado))
    : Math.round(Number(digitado) * 100) / 100

  // Sem os limites, sobram os erros que nem a senha do gerente libera.
  const semLimites: RegrasVenda['limites'] = new Map()
  const erroBasico = descontoPorItem
    ? itens.map((item) => erroDescontoItem(item, semLimites)).find(Boolean)
    : erroDescontoTotal(noTotal, subtotal, itens, semLimites)

  return {
    porItem: descontoPorItem,
    digitado,
    emPercentual,
    setDigitado,
    mudarEmPercentual(novo: boolean) {
      setEmPercentual(novo)
      // 10 reais não podem virar 10% sem a pessoa perceber.
      setDigitado('')
    },
    /** Em reais: o servidor só conhece esse valor. */
    valor: descontoPorItem ? nosItens : noTotal,
    erro: descontoPorItem
      ? itens.map((item) => erroDescontoItem(item, limites)).find(Boolean)
      : erroDescontoTotal(noTotal, subtotal, itens, limites),
    erroBasico,
  }
}

export type Desconto = ReturnType<typeof useDesconto>

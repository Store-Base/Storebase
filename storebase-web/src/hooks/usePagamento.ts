import { useState } from 'react'
import type { FormaPagamento } from '../types'
import { aceitaParcelas, calcularPagamento } from '../utils/pagamento'

interface CondicaoGravada {
  desconto: number
  formaPagamento: FormaPagamento | null
  parcelas: number
  taxaJuros: number
}

/** Desconto, forma de pagamento e parcelas da venda ou do orçamento, com as regras do servidor. */
export function usePagamento(subtotal: number, inicial?: CondicaoGravada) {
  const [desconto, setDesconto] = useState(inicial?.desconto ? String(inicial.desconto) : '')
  const [forma, setForma] = useState<FormaPagamento>(inicial?.formaPagamento ?? 'PIX')
  const [parcelas, setParcelas] = useState(inicial?.parcelas ?? 1)
  const [taxa, setTaxa] = useState(inicial?.taxaJuros ? String(inicial.taxaJuros) : '')

  const condicao = {
    desconto: Number(desconto),
    formaPagamento: forma,
    parcelas,
    taxaJuros: parcelas > 1 ? Number(taxa) : 0,
  }

  function mudarForma(nova: FormaPagamento) {
    setForma(nova)
    if (!aceitaParcelas(nova)) setParcelas(1)
  }

  return {
    /** O que os campos mostram, como a pessoa digitou. */
    campos: { desconto, forma, parcelas, taxa },
    setDesconto,
    mudarForma,
    setParcelas,
    setTaxa,
    /** O que vai para o servidor. */
    condicao,
    resumo: {
      ...condicao,
      subtotal,
      ...calcularPagamento(subtotal, condicao.desconto, parcelas, condicao.taxaJuros),
    },
    erros: {
      desconto:
        condicao.desconto < 0
          ? 'O desconto não pode ser negativo.'
          : condicao.desconto > subtotal
            ? 'O desconto não pode ser maior que o subtotal.'
            : undefined,
      taxa: condicao.taxaJuros < 0 ? 'A taxa não pode ser negativa.' : undefined,
    },
  }
}

export type Pagamento = ReturnType<typeof usePagamento>

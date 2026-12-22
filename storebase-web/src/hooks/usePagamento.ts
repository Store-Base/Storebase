import { useState } from 'react'
import { erroDescontoItem, erroDescontoTotal, type RegrasVenda } from '../utils/desconto'
import { calcularPagamento, descontoPercentual } from '../utils/pagamento'
import { type ItemCarrinho, totalNoCarrinho } from './useCarrinho'

interface CondicaoGravada {
  desconto: number
  formaPagamento: string
  parcelas: number
  taxaJuros: number
}

/** Desconto, forma de pagamento e parcelas da venda ou do orçamento, com as regras do servidor. */
export function usePagamento(
  itens: ItemCarrinho[],
  subtotal: number,
  { descontoPorItem, limites, formas }: RegrasVenda,
  inicial?: CondicaoGravada,
) {
  const [emPercentual, setEmPercentual] = useState(false)
  const [desconto, setDesconto] = useState(inicial?.desconto ? String(inicial.desconto) : '')
  const [forma, setForma] = useState(() => {
    const ativas = formas.filter(({ ativo }) => ativo)
    return (
      inicial?.formaPagamento ??
      (ativas.find(({ codigo }) => codigo === 'PIX') ?? ativas[0])?.codigo ??
      ''
    )
  })
  const [parcelas, setParcelas] = useState(inicial?.parcelas ?? 1)
  const [taxa, setTaxa] = useState(inicial?.taxaJuros ? String(inicial.taxaJuros) : '')

  function maximoParcelas(codigo: string): number {
    const doCadastro = formas.find((item) => item.codigo === codigo)?.maximoParcelas ?? 1
    // O orçamento pode manter as parcelas combinadas, mesmo que o cadastro tenha mudado.
    return codigo === inicial?.formaPagamento ? Math.max(doCadastro, inicial.parcelas) : doCadastro
  }

  // Em centavos, para a soma não acumular erro de arredondamento.
  const nosItens =
    itens.reduce(
      (soma, item) =>
        soma + Math.round((item.precoUnitario * item.quantidade - totalNoCarrinho(item)) * 100),
      0,
    ) / 100
  const noTotal = emPercentual
    ? descontoPercentual(subtotal, Number(desconto))
    : Math.round(Number(desconto) * 100) / 100
  const condicao = {
    // O servidor só conhece o desconto em reais.
    desconto: descontoPorItem ? nosItens : noTotal,
    formaPagamento: forma,
    parcelas,
    taxaJuros: parcelas > 1 ? Number(taxa) : 0,
  }

  function mudarForma(nova: string) {
    setForma(nova)
    setParcelas(Math.min(parcelas, maximoParcelas(nova)))
  }

  function mudarEmPercentual(novo: boolean) {
    setEmPercentual(novo)
    // 10 reais não podem virar 10% sem a pessoa perceber.
    setDesconto('')
  }

  return {
    /** O que os campos mostram, como a pessoa digitou. */
    campos: { emPercentual, desconto, forma, parcelas, taxa },
    descontoPorItem,
    /** As ativas e a que já estava no orçamento, mesmo desativada. */
    formas: formas.filter(({ ativo, codigo }) => ativo || codigo === inicial?.formaPagamento),
    maximoParcelas: maximoParcelas(forma),
    mudarEmPercentual,
    setDesconto,
    mudarForma,
    setParcelas,
    setTaxa,
    /** O que vai para o servidor. */
    condicao,
    resumo: {
      ...condicao,
      subtotal,
      porItem: descontoPorItem,
      ...calcularPagamento(subtotal, condicao.desconto, parcelas, condicao.taxaJuros),
    },
    erros: {
      desconto: descontoPorItem
        ? itens.map((item) => erroDescontoItem(item, limites)).find(Boolean)
        : erroDescontoTotal(noTotal, subtotal, itens, limites),
      taxa: condicao.taxaJuros < 0 ? 'A taxa não pode ser negativa.' : undefined,
    },
  }
}

export type Pagamento = ReturnType<typeof usePagamento>

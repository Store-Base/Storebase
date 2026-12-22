import { useState } from 'react'
import { erroDescontoItem, erroDescontoTotal, type RegrasVenda } from '../utils/desconto'
import { calcularPagamento, descontoPercentual, FORMA_CREDITO } from '../utils/pagamento'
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
  /** Crédito que o cliente escolhido tem na loja. */
  saldoCredito = 0,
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

  const [credito, setCredito] = useState('')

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
  // O servidor só conhece o desconto em reais.
  const descontoTotal = descontoPorItem ? nosItens : noTotal
  const aPagar = Math.round((subtotal - descontoTotal) * 100) / 100
  const creditoUsado = Math.round(Number(credito) * 100) / 100
  const soCredito = creditoUsado > 0 && creditoUsado === aPagar
  const condicao = {
    desconto: descontoTotal,
    formaPagamento: soCredito ? FORMA_CREDITO : forma,
    parcelas: soCredito ? 1 : parcelas,
    taxaJuros: !soCredito && parcelas > 1 ? Number(taxa) : 0,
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
    campos: { emPercentual, desconto, forma, parcelas, taxa, credito },
    saldoCredito,
    /** O maior crédito que cabe nesta venda. */
    maximoCredito: Math.max(0, Math.min(saldoCredito, aPagar)),
    /** O crédito cobre a venda inteira: não há o que pagar de outra forma. */
    soCredito,
    descontoPorItem,
    /** As ativas e a que já estava no orçamento, mesmo desativada. */
    formas: formas.filter(({ ativo, codigo }) => ativo || codigo === inicial?.formaPagamento),
    maximoParcelas: maximoParcelas(forma),
    mudarEmPercentual,
    setDesconto,
    mudarForma,
    setParcelas,
    setTaxa,
    setCredito,
    /** O que vai para o servidor. */
    condicao,
    creditoUsado,
    resumo: {
      ...condicao,
      subtotal,
      porItem: descontoPorItem,
      creditoUsado,
      ...calcularPagamento(
        subtotal,
        condicao.desconto,
        condicao.parcelas,
        condicao.taxaJuros,
        creditoUsado,
      ),
    },
    erros: {
      credito: erroCredito(creditoUsado, saldoCredito, aPagar),
      desconto: descontoPorItem
        ? itens.map((item) => erroDescontoItem(item, limites)).find(Boolean)
        : erroDescontoTotal(noTotal, subtotal, itens, limites),
      taxa: condicao.taxaJuros < 0 ? 'A taxa não pode ser negativa.' : undefined,
    },
  }
}

function erroCredito(usado: number, saldo: number, aPagar: number): string | undefined {
  if (usado < 0) return 'O crédito não pode ser negativo.'
  if (usado > saldo) return 'O cliente não tem esse crédito.'
  if (usado > 0 && usado > aPagar) return 'O crédito passa do valor da venda.'
  return undefined
}

export type Pagamento = ReturnType<typeof usePagamento>

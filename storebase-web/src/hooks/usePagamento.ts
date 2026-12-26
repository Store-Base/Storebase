import { useState } from 'react'
import type { RegrasVenda } from '../utils/desconto'
import { calcularPagamento, FORMA_CREDITO, valorAPagar } from '../utils/pagamento'
import type { Desconto } from './useDesconto'

interface CondicaoGravada {
  formaPagamento: string
  parcelas: number
  taxaJuros: number
}

/** Forma de pagamento e parcelas da venda ou do orçamento, com as regras do servidor. */
export function usePagamento(
  subtotal: number,
  desconto: Desconto,
  /** Os que somam ao total. */
  impostos: number,
  formas: RegrasVenda['formas'],
  inicial?: CondicaoGravada,
  /** Crédito que o cliente escolhido tem na loja. */
  saldoCredito = 0,
  /** O que estava digitado numa venda retomada. */
  rascunho?: { formaPagamento: string; parcelas: number; taxaJuros: string },
) {
  const [forma, setForma] = useState(() => {
    const ativas = formas.filter(({ ativo }) => ativo)
    return (
      ativas.find(({ codigo }) => codigo === rascunho?.formaPagamento)?.codigo ??
      inicial?.formaPagamento ??
      (ativas.find(({ codigo }) => codigo === 'PIX') ?? ativas[0])?.codigo ??
      ''
    )
  })
  const [parcelas, setParcelas] = useState(rascunho?.parcelas ?? inicial?.parcelas ?? 1)
  const [taxa, setTaxa] = useState(
    rascunho?.taxaJuros ?? (inicial?.taxaJuros ? String(inicial.taxaJuros) : ''),
  )

  const [credito, setCredito] = useState('')

  function maximoParcelas(codigo: string): number {
    const doCadastro = formas.find((item) => item.codigo === codigo)?.maximoParcelas ?? 1
    // O orçamento pode manter as parcelas combinadas, mesmo que o cadastro tenha mudado.
    return codigo === inicial?.formaPagamento ? Math.max(doCadastro, inicial.parcelas) : doCadastro
  }

  const aPagar = valorAPagar(subtotal, desconto.valor, impostos)
  const creditoUsado = Math.round(Number(credito) * 100) / 100
  const soCredito = creditoUsado > 0 && creditoUsado === aPagar
  const condicao = {
    desconto: desconto.valor,
    formaPagamento: soCredito ? FORMA_CREDITO : forma,
    parcelas: soCredito ? 1 : parcelas,
    taxaJuros: !soCredito && parcelas > 1 ? Number(taxa) : 0,
  }

  function mudarForma(nova: string) {
    setForma(nova)
    setParcelas(Math.min(parcelas, maximoParcelas(nova)))
  }

  return {
    /** O que os campos mostram, como a pessoa digitou. */
    campos: { forma, parcelas, taxa, credito },
    saldoCredito,
    /** O maior crédito que cabe nesta venda. */
    maximoCredito: Math.max(0, Math.min(saldoCredito, aPagar)),
    /** O crédito cobre a venda inteira: não há o que pagar de outra forma. */
    soCredito,
    /** As ativas e a que já estava no orçamento, mesmo desativada. */
    formas: formas.filter(({ ativo, codigo }) => ativo || codigo === inicial?.formaPagamento),
    maximoParcelas: maximoParcelas(forma),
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
      porItem: desconto.porItem,
      impostos,
      creditoUsado,
      ...calcularPagamento(aPagar, condicao.parcelas, condicao.taxaJuros, creditoUsado),
    },
    erros: {
      credito: erroCredito(creditoUsado, saldoCredito, aPagar),
      desconto: desconto.erro,
      taxa: condicao.taxaJuros < 0 ? 'A taxa não pode ser negativa.' : undefined,
    },
  }
}

function erroCredito(usado: number, saldo: number, aPagar: number): string | undefined {
  if (usado < 0) return 'O crédito não pode ser negativo.'
  if (usado > saldo) return 'O cliente não tem esse crédito.'
  if (usado > 0 && usado > aPagar) return 'O crédito passa do valor do pedido de venda.'
  return undefined
}

export type Pagamento = ReturnType<typeof usePagamento>

import type { Venda } from '../types'
import { formatarMoeda } from './formatadores'

/** As formas que já vêm no sistema, para mostrar o nome antes de o cadastro carregar. */
const NOMES_PADRAO: Record<string, string> = {
  PIX: 'PIX',
  DINHEIRO: 'Dinheiro',
  CARTAO_CREDITO: 'Cartão de crédito',
  CARTAO_DEBITO: 'Cartão de débito',
  BOLETO: 'Boleto',
}

/** Nome da forma gravada na venda. Venda antiga pode não ter forma. */
export function nomeFormaPagamento(
  codigo: string | null,
  formas: { codigo: string; nome: string }[] = [],
): string {
  if (!codigo) return 'Não informado'
  return formas.find((forma) => forma.codigo === codigo)?.nome ?? NOMES_PADRAO[codigo] ?? codigo
}

export const MAXIMO_PARCELAS = 12

function centavos(valor: number): number {
  return Math.round(valor * 100)
}

/** Valor do item na venda, já com o desconto dele. */
export function totalDoItem(item: {
  precoUnitario: number
  descontoUnitario: number
  quantidade: number
}): number {
  return (
    ((centavos(item.precoUnitario) - centavos(item.descontoUnitario)) * item.quantidade) / 100
  )
}

/** Quanto o percentual vale em reais, com 2 casas, como o servidor grava. */
export function descontoPercentual(subtotal: number, percentual: number): number {
  return Math.round((centavos(subtotal) * centavos(percentual)) / 10_000) / 100
}

export function somarItens(itens: { precoUnitario: number; quantidade: number }[]): number {
  return (
    itens.reduce((soma, item) => soma + centavos(item.precoUnitario) * item.quantidade, 0) / 100
  )
}

/**
 * A mesma conta do Dinheiro.total, no servidor: juros simples por parcela sobre o valor já
 * com desconto. Conta em centavos para não acumular erro de arredondamento.
 */
export function calcularPagamento(
  subtotal: number,
  desconto: number,
  parcelas: number,
  taxaJuros: number,
) {
  const base = centavos(subtotal) - centavos(desconto)
  const juros = parcelas > 1 ? Math.round((base * centavos(taxaJuros) * parcelas) / 10_000) : 0
  const total = (base + juros) / 100
  return { juros: juros / 100, total, valorParcela: total / parcelas }
}

/** Valores de uma venda gravada. O total gravado manda: os juros são o que ele tem além dos itens. */
export function resumoDaVenda({
  itens,
  desconto,
  total,
  parcelas,
  valorParcela,
  taxaJuros,
}: Venda) {
  const subtotal = somarItens(itens)
  const porItem = itens.some((item) => item.descontoUnitario > 0)
  const juros = (centavos(total) - centavos(subtotal) + centavos(desconto)) / 100
  return { subtotal, desconto, porItem, juros, total, parcelas, valorParcela, taxaJuros }
}

/** Linhas acima do total, iguais na tela e no comprovante. */
export function linhasDoPagamento({
  subtotal,
  desconto,
  porItem,
  juros,
  taxaJuros,
}: {
  subtotal: number
  desconto: number
  /** O desconto foi dado em cada item. */
  porItem: boolean
  juros: number
  taxaJuros: number
}): { nome: string; valor: string }[] {
  return [
    { nome: 'Subtotal', valor: formatarMoeda(subtotal) },
    ...(desconto > 0
      ? [
          {
            nome: porItem ? 'Desconto nos itens' : 'Desconto',
            valor: `- ${formatarMoeda(desconto)}`,
          },
        ]
      : []),
    ...(juros > 0
      ? [
          {
            nome: `Juros (${taxaJuros.toLocaleString('pt-BR')}% por parcela)`,
            valor: `+ ${formatarMoeda(juros)}`,
          },
        ]
      : []),
  ]
}

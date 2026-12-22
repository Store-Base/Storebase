import type { FormaPagamento, Venda } from '../types'
import { formatarMoeda } from './formatadores'

export const NOME_FORMA_PAGAMENTO: Record<FormaPagamento, string> = {
  PIX: 'PIX',
  DINHEIRO: 'Dinheiro',
  CARTAO_CREDITO: 'Cartão de crédito',
  CARTAO_DEBITO: 'Cartão de débito',
  BOLETO: 'Boleto',
}

export const OPCOES_FORMA_PAGAMENTO = Object.entries(NOME_FORMA_PAGAMENTO).map(
  ([valor, texto]) => ({ valor, texto }),
)

export type TipoDesconto = 'VALOR' | 'PERCENTUAL'

export const MAXIMO_PARCELAS = 12

/** Só estas formas aceitam mais de uma parcela. */
export function aceitaParcelas(forma: FormaPagamento): boolean {
  return forma === 'CARTAO_CREDITO' || forma === 'BOLETO'
}

function centavos(valor: number): number {
  return Math.round(valor * 100)
}

/** Quanto o percentual vale em reais, com 2 casas, como o servidor grava. */
export function descontoPercentual(subtotal: number, percentual: number): number {
  return Math.round((centavos(subtotal) * percentual) / 100) / 100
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
  const juros = (centavos(total) - centavos(subtotal) + centavos(desconto)) / 100
  return { subtotal, desconto, juros, total, parcelas, valorParcela, taxaJuros }
}

/** Linhas acima do total, iguais na tela e no comprovante. */
export function linhasDoPagamento({
  subtotal,
  desconto,
  juros,
  taxaJuros,
}: {
  subtotal: number
  desconto: number
  juros: number
  taxaJuros: number
}): { nome: string; valor: string }[] {
  return [
    { nome: 'Subtotal', valor: formatarMoeda(subtotal) },
    ...(desconto > 0 ? [{ nome: 'Desconto', valor: `- ${formatarMoeda(desconto)}` }] : []),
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

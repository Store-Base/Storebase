import type { FormaPagamento } from '../types'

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

export const MAXIMO_PARCELAS = 12

/** Só estas formas aceitam mais de uma parcela. */
export function aceitaParcelas(forma: FormaPagamento): boolean {
  return forma === 'CARTAO_CREDITO' || forma === 'BOLETO'
}

function centavos(valor: number): number {
  return Math.round(valor * 100)
}

export function somarItens(itens: { precoUnitario: number; quantidade: number }[]): number {
  return itens.reduce((soma, item) => soma + centavos(item.precoUnitario) * item.quantidade, 0) / 100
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

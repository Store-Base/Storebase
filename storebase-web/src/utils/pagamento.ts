import { centavosVezes } from './quantidade'
import type { Venda } from '../types'
import { formatarDiferenca, formatarMoeda } from './formatadores'

/** As formas que já vêm no sistema, para mostrar o nome antes de o cadastro carregar. */
const NOMES_PADRAO: Record<string, string> = {
  PIX: 'PIX',
  DINHEIRO: 'Dinheiro',
  CARTAO_CREDITO: 'Cartão de crédito',
  CARTAO_DEBITO: 'Cartão de débito',
  BOLETO: 'Boleto',
  CREDITO_DO_CLIENTE: 'Crédito do cliente',
  VARIAS: 'Várias formas',
  SINAL: 'Sinal e restante na entrega',
  CREDITO_FORNECEDOR: 'Crédito com o fornecedor',
}

/** Venda paga só com o crédito do cliente. Não está entre as formas do cadastro. */
export const FORMA_CREDITO = 'CREDITO_DO_CLIENTE'

/** Nome da forma gravada na venda. Venda antiga pode não ter forma. */
export function nomeFormaPagamento(
  codigo: string | null,
  formas: { codigo: string; nome: string }[] = [],
): string {
  if (!codigo) return 'Não informado'
  return formas.find((forma) => forma.codigo === codigo)?.nome ?? NOMES_PADRAO[codigo] ?? codigo
}

/** Forma, parcelas e o crédito usado, como "Boleto em 3x + crédito". */
export function textoPagamento(
  venda: {
    formaPagamento: string | null
    parcelas: number
    creditoUsado: number
    pagamentos?: { formaPagamento: string; valor: number }[]
  },
  nomeForma: (codigo: string | null) => string,
): string {
  if (venda.pagamentos?.length) {
    const partes = venda.pagamentos
      .map(({ formaPagamento, valor }) => `${nomeForma(formaPagamento)} ${formatarMoeda(valor)}`)
      .join(' + ')
    return venda.creditoUsado > 0 ? `${partes} + crédito` : partes
  }
  const parcelas = venda.parcelas > 1 ? ` em ${venda.parcelas}x` : ''
  const credito =
    venda.creditoUsado > 0 && venda.formaPagamento !== FORMA_CREDITO ? ' + crédito' : ''
  return nomeForma(venda.formaPagamento) + parcelas + credito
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
    // Bruto e desconto arredondam separados, como no servidor.
    (centavosVezes(centavos(item.precoUnitario), item.quantidade) -
      centavosVezes(centavos(item.descontoUnitario), item.quantidade)) / 100
  )
}

/** Quanto o percentual vale em reais, com 2 casas, como o servidor grava. */
export function descontoPercentual(subtotal: number, percentual: number): number {
  return Math.round((centavos(subtotal) * centavos(percentual)) / 10_000) / 100
}

export function somarItens(itens: { precoUnitario: number; quantidade: number }[]): number {
  return (
    itens.reduce((soma, item) => soma + centavosVezes(centavos(item.precoUnitario), item.quantidade), 0) / 100
  )
}

/**
 * A mesma conta do Dinheiro.total, no servidor: juros simples por parcela sobre o valor já
 * com desconto e impostos e sem o crédito do cliente. Conta em centavos para não acumular erro de arredondamento.
 */
export function calcularPagamento(
  /** Itens, menos o desconto, mais os impostos somados. */
  aPagar: number,
  parcelas: number,
  taxaJuros: number,
  creditoUsado = 0,
) {
  const base = centavos(aPagar) - centavos(creditoUsado)
  const juros = parcelas > 1 ? Math.round((base * centavos(taxaJuros) * parcelas) / 10_000) : 0
  return {
    juros: juros / 100,
    total: (centavos(creditoUsado) + base + juros) / 100,
    valorParcela: (base + juros) / 100 / parcelas,
  }
}

/** O que a venda custa antes dos juros, em centavos exatos. */
export function valorAPagar(subtotal: number, desconto: number, impostos: number): number {
  return (centavos(subtotal) - centavos(desconto) + centavos(impostos)) / 100
}

/**
 * Valores de uma venda gravada. O total gravado manda: na parcelada com taxa, os juros são o que ele tem
 * além dos itens. O resto é diferença, que vem de vendas gravadas por versões antigas do sistema.
 */
export function resumoDaVenda({
  itens,
  desconto,
  impostosSomados: impostos,
  total,
  parcelas,
  valorParcela,
  taxaJuros,
  creditoUsado,
  valorDevolvido,
}: Venda) {
  const subtotal = somarItens(itens)
  const porItem = itens.some((item) => item.descontoUnitario > 0)
  const alemDosItens = centavos(total) - centavos(valorAPagar(subtotal, desconto, impostos))
  const juros = parcelas > 1 && taxaJuros > 0 ? Math.max(alemDosItens, 0) : 0
  return {
    subtotal,
    desconto,
    porItem,
    impostos,
    juros: juros / 100,
    diferenca: (alemDosItens - juros) / 100,
    total,
    parcelas,
    valorParcela,
    taxaJuros,
    creditoUsado,
    valorDevolvido,
  }
}

/** Linhas acima do total, iguais na tela e no comprovante. */
export function linhasDoPagamento({
  subtotal,
  desconto,
  porItem,
  impostos,
  juros,
  diferenca = 0,
  taxaJuros,
}: {
  subtotal: number
  desconto: number
  /** O desconto foi dado em cada item. */
  porItem: boolean
  /** Só os que somam ao total. */
  impostos: number
  juros: number
  /** Só existe em venda gravada. */
  diferenca?: number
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
    ...(impostos > 0
      ? [{ nome: 'Impostos somados', valor: `+ ${formatarMoeda(impostos)}` }]
      : []),
    ...(juros > 0
      ? [
          {
            nome: `Juros (${taxaJuros.toLocaleString('pt-BR')}% por parcela)`,
            valor: `+ ${formatarMoeda(juros)}`,
          },
        ]
      : []),
    ...(diferenca !== 0
      ? [{ nome: 'Diferença no total gravado', valor: formatarDiferenca(diferenca) }]
      : []),
  ]
}

/** Linhas abaixo do total: o que saiu do crédito e o que já foi devolvido. */
export function linhasDepoisDoTotal({
  total,
  creditoUsado = 0,
  valorDevolvido = 0,
}: {
  total: number
  creditoUsado?: number
  valorDevolvido?: number
}): { nome: string; valor: string }[] {
  const restante = (centavos(total) - centavos(creditoUsado)) / 100
  return [
    ...(creditoUsado > 0
      ? [
          { nome: 'Pago com crédito', valor: formatarMoeda(creditoUsado) },
          { nome: 'Restante', valor: formatarMoeda(restante) },
        ]
      : []),
    ...(valorDevolvido > 0
      ? [{ nome: 'Já devolvido', valor: `- ${formatarMoeda(valorDevolvido)}` }]
      : []),
  ]
}

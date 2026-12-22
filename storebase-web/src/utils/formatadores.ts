const MOEDA = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const PERCENTUAL = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 2 })
const DATA_HORA = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short' })

/** Código automático: o id com 6 dígitos (D25). */
export function formatarCodigo(id: number): string {
  return String(id).padStart(6, '0')
}

export function formatarMoeda(valor: number): string {
  return MOEDA.format(valor)
}

/** Data e hora ISO sem fuso, como a API devolve. */
export function formatarDataHora(iso: string): string {
  return DATA_HORA.format(new Date(iso))
}

/** Margem sobre o preço de venda (D07). */
export function formatarMargem(preco: number, custo: number): string {
  return preco > 0 ? PERCENTUAL.format((preco - custo) / preco) : 'sem preço'
}

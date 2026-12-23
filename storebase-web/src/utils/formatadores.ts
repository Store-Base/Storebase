import type { Periodo } from '../types'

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

/** Com o sinal antes do valor, como as outras linhas do resumo da venda. */
export function formatarDiferenca(valor: number): string {
  return `${valor < 0 ? '-' : '+'} ${formatarMoeda(Math.abs(valor))}`
}

/** Data e hora ISO sem fuso, como a API devolve. */
export function formatarDataHora(iso: string): string {
  return DATA_HORA.format(new Date(iso))
}

/** AAAA-MM-DD, sem passar por fuso horário. */
export function formatarData(iso: string): string {
  return iso.slice(0, 10).split('-').reverse().join('/')
}

/** "De 01/01/2026 até 31/01/2026". */
export function textoPeriodo({ dataInicio, dataFim }: Periodo): string {
  return `De ${formatarData(dataInicio)} até ${formatarData(dataFim)}`
}

/** Quanto a parte representa do total. */
export function formatarParticipacao(parte: number, total: number): string {
  return PERCENTUAL.format(total > 0 ? parte / total : 0)
}

export function soNumeros(texto: string): string {
  return texto.replace(/\D/g, '')
}

/** Fixo com 10 dígitos ou celular com 11. Aceita o número pela metade, durante a digitação. */
export function formatarTelefone(texto: string): string {
  const numeros = soNumeros(texto).slice(0, 11)
  if (numeros.length <= 2) return numeros
  const corte = numeros.length === 11 ? 7 : 6
  const fim = numeros.slice(corte)
  return `(${numeros.slice(0, 2)}) ${numeros.slice(2, corte)}${fim && `-${fim}`}`
}

export function formatarCep(texto: string): string {
  return soNumeros(texto)
    .slice(0, 8)
    .replace(/^(\d{5})(\d)/, '$1-$2')
}

/** Margem sobre o preço de venda (D07). */
export function formatarMargem(preco: number, custo: number): string {
  return preco > 0 ? PERCENTUAL.format((preco - custo) / preco) : 'sem preço'
}

import type { ChartOptions } from 'chart.js'

/**
 * Cores fixas, e não as variáveis do index.css, porque o canvas não acompanha o CSS. O par
 * azul e laranja se distingue nos dois temas, também por quem não diferencia verde e vermelho.
 */
const CORES = {
  claro: { azul: '#2a78d6', laranja: '#eb6834', texto: '#56606b', grade: '#dee2e6' },
  escuro: { azul: '#3987e5', laranja: '#d95926', texto: '#9aa7b8', grade: '#323b4a' },
}

export type CorSerie = 'azul' | 'laranja'

export function coresDoGrafico(escuro: boolean) {
  return escuro ? CORES.escuro : CORES.claro
}

const MOEDA_CURTA = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  notation: 'compact',
  maximumFractionDigits: 1,
})

export function moedaCurta(valor: number): string {
  return MOEDA_CURTA.format(valor)
}

/** Comum a todos: ocupa a altura da caixa e não anima, para trocar de tema sem piscar. */
export const OPCOES_BASE = {
  responsive: true,
  maintainAspectRatio: false,
  animation: false,
} satisfies ChartOptions

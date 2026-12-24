import { Chart, type ChartOptions } from 'chart.js'

/**
 * Cores fixas, e não as variáveis do index.css, porque o canvas não acompanha o CSS. O par
 * azul e laranja se distingue nos dois temas, também por quem não diferencia verde e vermelho.
 * As cinco, nesta ordem, também: vizinhas na rosca continuam distintas.
 */
const CORES = {
  claro: { azul: '#2a78d6', laranja: '#eb6834', verde: '#1baf7a', amarelo: '#eda100', roxo: '#4a3aa7', texto: '#56606b', grade: '#dee2e6', fundo: '#ffffff' },
  escuro: { azul: '#3987e5', laranja: '#d95926', verde: '#199e70', amarelo: '#c98500', roxo: '#9085e9', texto: '#9aa7b8', grade: '#323b4a', fundo: '#1a1f28' },
}

export type CorSerie = 'azul' | 'laranja' | 'verde' | 'amarelo' | 'roxo'

/** As letras e o contraste escolhidos no alto também valem dentro do desenho. */
export function coresDoGrafico(escuro: boolean) {
  const raiz = document.documentElement
  const letra = raiz.dataset.letra
  Chart.defaults.font.size = letra === 'maior' ? 15 : letra === 'grande' ? 13.5 : 12
  const cores = escuro ? CORES.escuro : CORES.claro
  if (!raiz.classList.contains('contraste')) return cores
  return escuro
    ? { ...cores, texto: '#ffffff', grade: '#777777', fundo: '#000000' }
    : { ...cores, texto: '#000000', grade: '#767676' }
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

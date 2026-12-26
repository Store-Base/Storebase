/** Quantidade de produto: até 3 casas. O servidor confere as casas que cada produto aceita. */

export const CASAS_MAXIMAS = 3

/** Aceita vírgula ou ponto. Devolve NaN quando não é uma quantidade (vazio, letras ou casas demais). */
export function lerQuantidade(texto: string | number): number {
  const limpo = String(texto).trim().replace(',', '.')
  return /^\d+(\.\d{0,3})?$/.test(limpo) ? Number(limpo) : NaN
}

export function quantidadeValida(texto: string | number): boolean {
  return lerQuantidade(texto) > 0
}

/** 1.5 vira "1,5"; inteiro continua sem casas. */
export function formatarQuantidade(valor: number): string {
  return valor.toLocaleString('pt-BR', { maximumFractionDigits: CASAS_MAXIMAS, useGrouping: false })
}

/** Soma sem a sobra do ponto flutuante (0,1 + 0,2). */
export function arredondarQuantidade(valor: number): number {
  return Math.round(valor * 1000) / 1000
}

/**
 * Preço em centavos vezes a quantidade, arredondado como no servidor (meio centavo para cima). A conta é feita em
 * inteiros para 1,005 x R$ 1,00 não virar 100,4999.
 */
export function centavosVezes(centavos: number, quantidade: number): number {
  return Math.round((centavos * Math.round(quantidade * 1000)) / 1000)
}

export function valorVezes(preco: number, quantidade: number): number {
  return centavosVezes(Math.round(preco * 100), quantidade) / 100
}

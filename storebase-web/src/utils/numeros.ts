export const formatarPercentual = (valor: number) =>
  `${valor.toLocaleString('pt-BR', { maximumFractionDigits: 2 })}%`

export const formatarVariacao = (valor: number) => `${valor > 0 ? '+' : ''}${formatarPercentual(valor)}`

/** Número digitado, com vírgula ou ponto; nulo se não for um número de zero para cima. */
export function lerNumero(texto: string): number | null {
  const limpo = texto.trim()
  const valor = Number(limpo.includes(',') ? limpo.replace(/\./g, '').replace(',', '.') : limpo)
  return limpo !== '' && Number.isFinite(valor) && valor >= 0 ? valor : null
}

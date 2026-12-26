export interface LinhaHorario {
  dias: string
  inicio: string
  fim: string
  preco: string
}

export function horarioIncompleto(h: LinhaHorario): string | undefined {
  if (!h.dias) return 'Escolha ao menos um dia.'
  if (!h.inicio || !h.fim || h.fim <= h.inicio) return 'O fim deve ser depois do início.'
  if (!(Number(h.preco) > 0)) return 'Informe o preço.'
  return undefined
}

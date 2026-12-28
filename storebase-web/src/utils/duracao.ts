/** 90 vira "1h30"; abaixo de uma hora, "45 min". */
export function formatarDuracao(minutos: number): string {
  if (minutos < 60) return `${minutos} min`
  return `${Math.floor(minutos / 60)}h${String(minutos % 60).padStart(2, '0')}`
}

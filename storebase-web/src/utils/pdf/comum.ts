import type { jsPDF } from 'jspdf'

export const MARGEM = 15
export const AZUL = '#1e3a5f'
export const CINZA = '#56606b'
export const VERMELHO = '#b3261e'

/** Onde a última tabela terminou. O tipo do jsPDF não traz o que o autoTable acrescenta. */
export function fimDaTabela(doc: jsPDF): number {
  return (doc as jsPDF & { lastAutoTable: { finalY: number } }).lastAutoTable.finalY
}

/**
 * Selos próprios, só com o nome e uma cor: as marcas das bandeiras são registradas e o repositório é público, então
 * os logotipos não vão junto. Cada empresa pode enviar a própria imagem, que fica no banco de dados dela.
 */
export const BANDEIRAS: { codigo: string; nome: string; cor: string }[] = [
  { codigo: 'VISA', nome: 'Visa', cor: '#1e3a8a' },
  { codigo: 'MASTERCARD', nome: 'Mastercard', cor: '#9a3412' },
  { codigo: 'ELO', nome: 'Elo', cor: '#111827' },
  { codigo: 'AMEX', nome: 'American Express', cor: '#0369a1' },
  { codigo: 'HIPERCARD', nome: 'Hipercard', cor: '#991b1b' },
  { codigo: 'OUTRA', nome: 'Outra', cor: '#475569' },
]

export function nomeBandeira(codigo: string | null | undefined): string {
  return BANDEIRAS.find((b) => b.codigo === codigo)?.nome ?? ''
}

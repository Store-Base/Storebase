import type { Papel } from '../types'

export const NOME_PAPEL: Record<Papel, string> = {
  A4: 'Folha A4',
  A5: 'Folha A5',
  BOBINA_80: 'Bobina 80 mm',
  BOBINA_58: 'Bobina 58 mm',
}

export const PAPEIS = Object.keys(NOME_PAPEL) as Papel[]
export const BOBINAS: Papel[] = ['BOBINA_80', 'BOBINA_58']

/** O último papel usado neste computador para cada documento: a impressora não muda a cada venda. */
export function lerPapel(documento: string, validos: Papel[] = PAPEIS): Papel | undefined {
  const gravado = localStorage.getItem(`storebase.papel.${documento}`) as Papel | null
  return gravado && validos.includes(gravado) ? gravado : undefined
}

export function gravarPapel(documento: string, papel: Papel): void {
  localStorage.setItem(`storebase.papel.${documento}`, papel)
}

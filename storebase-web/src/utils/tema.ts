import { NOMES_PALETAS, type NomePaleta } from './paletas'

export type Tema = 'claro' | 'escuro' | 'sistema'

/** Também usada no index.html, que aplica o tema antes do React. */
const CHAVE_TEMA = 'storebase.tema'

export function lerTema(): Tema {
  const salvo = localStorage.getItem(CHAVE_TEMA)
  return salvo === 'claro' || salvo === 'escuro' ? salvo : 'sistema'
}

export function gravarTema(tema: Tema): void {
  localStorage.setItem(CHAVE_TEMA, tema)
}

const CHAVE_PALETA = 'storebase.paleta'
const CHAVE_CALCULADORA = 'storebase.calculadora'

/** As cores que a pessoa escolheu para si. Nulo: as da empresa. */
export function lerPaleta(): NomePaleta | null {
  const salva = localStorage.getItem(CHAVE_PALETA)
  return NOMES_PALETAS.find((nome) => nome === salva) ?? null
}

export function gravarPaleta(paleta: NomePaleta | null): void {
  if (paleta) localStorage.setItem(CHAVE_PALETA, paleta)
  else localStorage.removeItem(CHAVE_PALETA)
}

/** Se o botão da calculadora aparece no alto. */
export function lerCalculadora(): boolean {
  return localStorage.getItem(CHAVE_CALCULADORA) !== 'nao'
}

export function gravarCalculadora(mostrar: boolean): void {
  localStorage.setItem(CHAVE_CALCULADORA, mostrar ? 'sim' : 'nao')
}

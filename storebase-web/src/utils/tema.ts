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

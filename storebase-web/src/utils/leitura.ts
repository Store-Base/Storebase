/** Tamanho das letras e contraste, guardados no navegador, como o tema. */
export type TamanhoLetra = 'normal' | 'grande' | 'maior'

export interface Leitura {
  letra: TamanhoLetra
  contraste: boolean
}

/** Também usadas no index.html, que aplica antes do React. */
const CHAVE_LETRA = 'storebase.letra'
const CHAVE_CONTRASTE = 'storebase.contraste'

export function lerLeitura(): Leitura {
  const letra = localStorage.getItem(CHAVE_LETRA)
  return {
    letra: letra === 'grande' || letra === 'maior' ? letra : 'normal',
    contraste: localStorage.getItem(CHAVE_CONTRASTE) === 'alto',
  }
}

/** Grava e já muda a página, antes de o React redesenhar os gráficos. */
export function gravarLeitura({ letra, contraste }: Leitura): void {
  localStorage.setItem(CHAVE_LETRA, letra)
  localStorage.setItem(CHAVE_CONTRASTE, contraste ? 'alto' : 'normal')
  document.documentElement.dataset.letra = letra
  document.documentElement.classList.toggle('contraste', contraste)
}

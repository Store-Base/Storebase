/** Leitura fácil: letras, espaços e contraste. Ficam no navegador, como o tema, e seguem o login. */
export type TamanhoLetra = 'normal' | 'grande' | 'maior' | 'enorme'

export interface Leitura {
  letra: TamanhoLetra
  contraste: boolean
  /** "ampla" deixa botões e campos mais altos e as linhas mais separadas. */
  folga: 'normal' | 'ampla'
  semAnimacao: boolean
  sublinharLinks: boolean
}

export const TAMANHOS_LETRA: { valor: TamanhoLetra; texto: string }[] = [
  { valor: 'normal', texto: 'Normal' },
  { valor: 'grande', texto: 'Grande' },
  { valor: 'maior', texto: 'Muito grande' },
  { valor: 'enorme', texto: 'Enorme' },
]

/** Também usadas no index.html, que aplica antes do React. */
const CHAVE_LETRA = 'storebase.letra'
const CHAVE_CONTRASTE = 'storebase.contraste'
const CHAVE_FOLGA = 'storebase.folga'
const CHAVE_ANIMACAO = 'storebase.animacao'
const CHAVE_LINKS = 'storebase.links'

export function lerLeitura(): Leitura {
  const letra = localStorage.getItem(CHAVE_LETRA)
  return {
    letra: TAMANHOS_LETRA.find(({ valor }) => valor === letra)?.valor ?? 'normal',
    contraste: localStorage.getItem(CHAVE_CONTRASTE) === 'alto',
    folga: localStorage.getItem(CHAVE_FOLGA) === 'ampla' ? 'ampla' : 'normal',
    semAnimacao: localStorage.getItem(CHAVE_ANIMACAO) === 'menos',
    sublinharLinks: localStorage.getItem(CHAVE_LINKS) === 'sublinhados',
  }
}

/** Grava e já muda a página, antes de o React redesenhar os gráficos. */
export function gravarLeitura(leitura: Leitura): void {
  const animacao = leitura.semAnimacao ? 'menos' : 'normal'
  const links = leitura.sublinharLinks ? 'sublinhados' : 'normal'
  localStorage.setItem(CHAVE_LETRA, leitura.letra)
  localStorage.setItem(CHAVE_CONTRASTE, leitura.contraste ? 'alto' : 'normal')
  localStorage.setItem(CHAVE_FOLGA, leitura.folga)
  localStorage.setItem(CHAVE_ANIMACAO, animacao)
  localStorage.setItem(CHAVE_LINKS, links)
  const pagina = document.documentElement
  pagina.dataset.letra = leitura.letra
  pagina.dataset.folga = leitura.folga
  pagina.dataset.animacao = animacao
  pagina.dataset.links = links
  pagina.classList.toggle('contraste', leitura.contraste)
}

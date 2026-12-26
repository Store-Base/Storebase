import { useSyncExternalStore } from 'react'

/** Um liga e desliga que o botão do alto e a janela, em lugares diferentes da árvore, enxergam juntos. */
export function criarLigado() {
  let ligado = false
  const ouvintes = new Set<() => void>()
  const observar = (ouvinte: () => void) => {
    ouvintes.add(ouvinte)
    return () => ouvintes.delete(ouvinte)
  }
  const mudar = (novo: boolean) => {
    ligado = novo
    ouvintes.forEach((ouvinte) => ouvinte())
  }
  const useLigado = () => useSyncExternalStore(observar, () => ligado)
  return {
    useLigado,
    mudar,
    alternar: () => mudar(!ligado),
  }
}

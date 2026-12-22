const TAMANHO_PAGINA = 10

/** Recorta a página no navegador. Sai quando a API paginar no servidor (T16). */
export function paginar<T>(lista: T[], pagina: number) {
  const totalPaginas = Math.max(1, Math.ceil(lista.length / TAMANHO_PAGINA))
  // Ao inativar o último item da última página, volta para a anterior.
  const atual = Math.min(pagina, totalPaginas - 1)
  const inicio = atual * TAMANHO_PAGINA
  return { linhas: lista.slice(inicio, inicio + TAMANHO_PAGINA), pagina: atual, totalPaginas }
}

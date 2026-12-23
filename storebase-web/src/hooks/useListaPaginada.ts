import { useCallback, useEffect, useState } from 'react'
import type { FiltroPagina, Pagina } from '../types'
import { useConsulta } from './useConsulta'

const ESPERA_BUSCA_MS = 300

/**
 * Lista com busca e página feitas no servidor. Passe uma função estável, do serviço.
 * A busca espera a pessoa parar de digitar, e a lista anterior fica na tela até a nova chegar.
 */
export function useListaPaginada<T>(
  listar: (filtro: FiltroPagina) => Promise<Pagina<T>>,
  buscaInicial = '',
) {
  const [busca, setBusca] = useState(buscaInicial)
  const [filtro, setFiltro] = useState<FiltroPagina>({ page: 0, search: buscaInicial })

  useEffect(() => {
    const espera = setTimeout(() => {
      const search = busca.trim()
      setFiltro((atual) => (atual.search === search ? atual : { page: 0, search }))
    }, ESPERA_BUSCA_MS)
    return () => clearTimeout(espera)
  }, [busca])

  const consultar = useCallback(
    async () => ({ origem: listar, resposta: await listar(filtro) }),
    [listar, filtro],
  )
  const { ultimosDados, carregando, falhou, recarregar } = useConsulta(consultar)
  // Ao trocar de lista (ativos e inativos), as linhas da outra não servem.
  const pagina = !falhou && ultimosDados?.origem === listar ? ultimosDados.resposta : null

  const setPagina = useCallback((page: number) => setFiltro((atual) => ({ ...atual, page })), [])
  return {
    busca,
    setBusca,
    setPagina,
    linhas: pagina?.content ?? [],
    /** Nula sem nenhum registro. */
    paginacao:
      pagina && pagina.totalElements > 0
        ? {
            pagina: pagina.currentPage,
            totalPaginas: pagina.totalPages,
            totalItens: pagina.totalElements,
          }
        : null,
    carregando: carregando && !pagina,
    falhou,
    recarregar,
  }
}

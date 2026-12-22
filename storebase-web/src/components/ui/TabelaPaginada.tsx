import { type ComponentProps, useState } from 'react'
import { paginar } from '../../utils/pagina'
import { Paginacao } from './Paginacao'
import { Tabela } from './Tabela'

/** Tabela que recorta a página no navegador, para a lista que já veio inteira. */
export function TabelaPaginada<T>({ linhas: todas, ...resto }: ComponentProps<typeof Tabela<T>>) {
  const [paginaPedida, setPaginaPedida] = useState(0)
  const { linhas, pagina, totalPaginas } = paginar(todas, paginaPedida)
  return (
    <>
      <Tabela linhas={linhas} {...resto} />
      {todas.length > 0 && (
        <Paginacao
          pagina={pagina}
          totalPaginas={totalPaginas}
          totalItens={todas.length}
          aoMudar={setPaginaPedida}
        />
      )}
    </>
  )
}

import type { ReactNode } from 'react'
import { Carregando } from './Carregando'
import { Vazio } from './Vazio'

export interface Coluna<T> {
  titulo: string
  celula: (linha: T) => ReactNode
  /** Valores e quantidades ficam à direita. */
  numerica?: boolean
}

interface TabelaProps<T> {
  /** Descrição lida pelo leitor de tela; não aparece. */
  legenda: string
  colunas: Coluna<T>[]
  linhas: T[]
  chave: (linha: T) => string | number
  carregando?: boolean
  /** O que mostrar sem nenhuma linha. */
  vazio?: ReactNode
}

export function Tabela<T>({
  legenda,
  colunas,
  linhas,
  chave,
  carregando = false,
  vazio = <Vazio titulo="Nenhum registro encontrado" />,
}: TabelaProps<T>) {
  if (carregando) return <Carregando />
  if (linhas.length === 0) return vazio

  return (
    // Com foco, a tabela larga rola pelo teclado em tela pequena.
    <div
      role="region"
      aria-label={legenda}
      tabIndex={0}
      className="overflow-x-auto rounded-md border border-borda bg-superficie"
    >
      <table className="w-full text-left text-sm">
        <caption className="sr-only">{legenda}</caption>
        <thead className="bg-rebaixado text-texto-suave">
          <tr>
            {colunas.map((coluna) => (
              <th
                key={coluna.titulo}
                scope="col"
                className={`px-4 py-2.5 font-semibold ${coluna.numerica ? 'text-right' : ''}`}
              >
                {coluna.titulo}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {linhas.map((linha) => (
            <tr key={chave(linha)} className="border-t border-borda hover:bg-realce">
              {colunas.map((coluna) => (
                <td
                  key={coluna.titulo}
                  className={`px-4 py-2.5 ${coluna.numerica ? 'text-right tabular-nums' : ''}`}
                >
                  {coluna.celula(linha)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

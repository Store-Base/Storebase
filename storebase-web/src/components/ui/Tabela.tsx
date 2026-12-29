import { Columns3 } from 'lucide-react'
import { type ReactNode, use, useState } from 'react'
import { toast } from 'sonner'
import { LayoutListasContext } from '../../contexts/LayoutListasContext'
import { useIdioma } from '../../hooks/useIdioma'
import { FIXA, LARGURAS, organizar } from '../../utils/layoutLista'
import { ColunasModal } from './ColunasModal'
import { Carregando } from './Carregando'
import { Vazio } from './Vazio'
import { formatarQuantidade } from '../../utils/quantidade'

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
  /** A pessoa escolhe colunas, ordem e largura, guardadas pela legenda. */
  ajustavel?: boolean
}

/** Número solto na célula é quantidade ou contagem: sai com vírgula (1,5). */
function conteudo<T>(coluna: Coluna<T>, linha: T): ReactNode {
  const valor = coluna.celula(linha)
  return typeof valor === 'number' ? formatarQuantidade(valor) : valor
}

export function Tabela<T>({
  legenda,
  colunas: todas,
  linhas,
  chave,
  carregando = false,
  vazio = <Vazio titulo="Nenhum registro encontrado" />,
  ajustavel = false,
}: TabelaProps<T>) {
  const listas = use(LayoutListasContext)
  const { t } = useIdioma()
  const [ajustando, setAjustando] = useState(false)
  const pode = ajustavel && listas !== null
  const escolhas = pode
    ? organizar(
        todas.map((coluna) => coluna.titulo),
        listas.layouts[legenda] ?? [],
      )
    : []
  const colunas: (Coluna<T> & { classe?: string })[] = pode
    ? [
        ...escolhas
          .filter(({ visivel }) => visivel)
          .map(({ titulo, largura }) => ({
            ...todas.find((coluna) => coluna.titulo === titulo)!,
            classe: LARGURAS.find(({ valor }) => valor === largura)?.classe,
          })),
        ...todas.filter(({ titulo }) => titulo === FIXA),
      ]
    : todas

  if (carregando) return <Carregando />
  if (linhas.length === 0) return vazio

  const tabela = (
    // Com foco, a tabela larga rola pelo teclado em tela pequena.
    <div
      role="region"
      aria-label={t(legenda)}
      tabIndex={0}
      className="overflow-x-auto rounded-md border border-borda bg-superficie"
    >
      <table className="w-full text-left text-sm">
        <caption className="sr-only">{t(legenda)}</caption>
        <thead className="bg-rebaixado text-texto-suave">
          <tr>
            {colunas.map((coluna) => (
              <th
                key={coluna.titulo}
                scope="col"
                className={`px-4 py-2.5 font-semibold ${coluna.numerica ? 'text-right' : ''}`}
              >
                {t(coluna.titulo)}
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
                  {coluna.classe ? <div className={coluna.classe}>{conteudo(coluna, linha)}</div> : conteudo(coluna, linha)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
  if (!pode) return tabela

  return (
    <div>
      <div className="mb-1 flex justify-end print:hidden">
        <button
          type="button"
          onClick={() => setAjustando(true)}
          className="inline-flex min-h-8 items-center gap-1 rounded-md px-2 text-sm text-texto-suave hover:bg-realce"
        >
          <Columns3 aria-hidden className="size-4" /> {t('Colunas')}
        </button>
      </div>
      {tabela}
      {ajustando && (
        <ColunasModal
          inicial={escolhas}
          aoFechar={() => setAjustando(false)}
          aoGuardar={(novas) => {
            setAjustando(false)
            listas.guardar(legenda, novas).then(
              () => toast.success(novas ? 'Colunas salvas.' : 'Lista no padrão.'),
              // O http.ts já mostrou o aviso.
              () => {},
            )
          }}
        />
      )}
    </div>
  )
}

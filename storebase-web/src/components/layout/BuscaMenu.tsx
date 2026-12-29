import { Search } from 'lucide-react'
import { type KeyboardEvent, useId, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useIdioma } from '../../hooks/useIdioma'
import type { Tela } from '../../routes/telas'

interface BuscaMenuProps {
  busca: string
  aoMudar: (busca: string) => void
  /** Nulo sem nada digitado: o menu normal fica à vista. */
  achadas: Tela[] | null
  aoNavegar: () => void
}

/** Campo do menu que filtra as telas. Setas escolhem, Enter abre, Esc limpa. */
export function BuscaMenu({ busca, aoMudar, achadas, aoNavegar }: BuscaMenuProps) {
  const { tForaFiscal, tTela } = useIdioma()
  const [marcada, setMarcada] = useState(0)
  const navegar = useNavigate()
  const id = useId()

  function aoTeclar(evento: KeyboardEvent<HTMLInputElement>) {
    if (evento.key === 'Escape' && busca) {
      // Só limpa: o mesmo Esc não fecha o menu em tela pequena.
      evento.nativeEvent.stopImmediatePropagation()
      evento.preventDefault()
      aoMudar('')
      return
    }
    if (!achadas?.length) return
    if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
      evento.preventDefault()
      const passo = evento.key === 'ArrowDown' ? 1 : -1
      setMarcada((atual) => (atual + passo + achadas.length) % achadas.length)
    } else if (evento.key === 'Enter') {
      navegar(achadas[marcada].caminho)
      aoNavegar()
    }
  }

  return (
    <div role="search" className="mb-2">
      <div className="relative">
        <Search aria-hidden className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2" />
        <input
          type="search"
          role="combobox"
          aria-label={tForaFiscal('Buscar no menu')}
          aria-expanded={achadas !== null}
          aria-controls={id}
          aria-activedescendant={achadas?.length ? `${id}-${marcada}` : undefined}
          placeholder={tForaFiscal('Buscar no menu')}
          value={busca}
          onChange={(evento) => {
            aoMudar(evento.target.value)
            setMarcada(0)
          }}
          onKeyDown={aoTeclar}
          className="min-h-10 w-full rounded-md border border-white/30 bg-transparent pr-2 pl-9 text-sm text-white placeholder:text-white/70 focus-visible:outline-white"
        />
      </div>
      {achadas && (
        <ul id={id} role="listbox" aria-label={tForaFiscal('Telas encontradas')} className="mt-2 flex flex-col gap-1">
          {achadas.map(({ caminho, titulo, grupo }, i) => (
            <li key={caminho} id={`${id}-${i}`} role="option" aria-selected={i === marcada}>
              <Link
                to={caminho}
                tabIndex={-1}
                onClick={aoNavegar}
                className={`block rounded-md px-3 py-2 text-sm font-medium text-white hover:bg-barra-realce ${i === marcada ? 'bg-barra-realce' : ''}`}
              >
                {tTela(caminho, titulo)}
                {grupo && (
                  <span className="block text-xs font-normal text-white/70">{tForaFiscal(grupo.titulo)}</span>
                )}
              </Link>
            </li>
          ))}
        </ul>
      )}
      {achadas?.length === 0 && (
        <p role="status" className="px-3 py-2 text-sm">
          {tForaFiscal('Nenhuma tela com esse nome.')}
        </p>
      )}
    </div>
  )
}

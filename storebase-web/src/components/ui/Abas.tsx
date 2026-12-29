import { type KeyboardEvent, type ReactNode, useEffect, useId, useRef } from 'react'
import { useIdioma } from '../../hooks/useIdioma'

interface AbasProps<T extends string> {
  /** Nome do conjunto, lido pelo leitor de tela. */
  rotulo: string
  abas: { id: T; titulo: string; conteudo: ReactNode }[]
  ativa: T
  aoMudar: (id: T) => void
}

/** As setas, Home e End trocam de aba pelo teclado. */
export function Abas<T extends string>({ rotulo, abas, ativa, aoMudar }: AbasProps<T>) {
  const idBase = useId()
  const refLista = useRef<HTMLDivElement>(null)
  const { t } = useIdioma()

  // No celular as abas deslizam: a escolhida não pode ficar fora da vista.
  useEffect(() => {
    const lista = refLista.current
    const aba = lista?.querySelector<HTMLElement>('[aria-selected=true]')
    if (!lista || !aba) return
    const sobra = aba.getBoundingClientRect().left - lista.getBoundingClientRect().left
    if (sobra < 0) lista.scrollLeft += sobra
    else if (sobra + aba.offsetWidth > lista.clientWidth) {
      lista.scrollLeft += sobra + aba.offsetWidth - lista.clientWidth
    }
  }, [ativa])

  function aoTeclar(evento: KeyboardEvent) {
    const atual = abas.findIndex((aba) => aba.id === ativa)
    const destino = {
      ArrowRight: (atual + 1) % abas.length,
      ArrowLeft: (atual - 1 + abas.length) % abas.length,
      Home: 0,
      End: abas.length - 1,
    }[evento.key]
    if (destino === undefined) return
    evento.preventDefault()
    aoMudar(abas[destino].id)
    refLista.current?.querySelectorAll<HTMLButtonElement>('[role=tab]')[destino].focus()
  }

  return (
    <div>
      <div
        ref={refLista}
        role="tablist"
        aria-label={t(rotulo)}
        onKeyDown={aoTeclar}
        className="mb-4 flex gap-1 overflow-x-auto border-b border-borda print:hidden"
      >
        {abas.map(({ id, titulo }) => (
          <button
            key={id}
            type="button"
            role="tab"
            id={`${idBase}-${id}`}
            aria-selected={id === ativa}
            aria-controls={`${idBase}-${id}-painel`}
            tabIndex={id === ativa ? 0 : -1}
            onClick={() => aoMudar(id)}
            className={`shrink-0 border-b-2 px-4 py-2 text-sm font-medium ${
              id === ativa
                ? 'border-destaque text-destaque'
                : 'border-transparent text-texto-suave hover:text-texto'
            }`}
          >
            {t(titulo)}
          </button>
        ))}
      </div>
      {abas.map(({ id, conteudo }) => (
        <div
          key={id}
          role="tabpanel"
          id={`${idBase}-${id}-painel`}
          aria-labelledby={`${idBase}-${id}`}
          hidden={id !== ativa}
        >
          {conteudo}
        </div>
      ))}
    </div>
  )
}

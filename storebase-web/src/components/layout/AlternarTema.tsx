import { Monitor, Moon, Sun } from 'lucide-react'
import { useTema } from '../../hooks/useTema'

const OPCOES = {
  claro: { nome: 'claro', icone: Sun, proximo: 'escuro' },
  escuro: { nome: 'escuro', icone: Moon, proximo: 'sistema' },
  sistema: { nome: 'do sistema', icone: Monitor, proximo: 'claro' },
} as const

/** Passa por claro, escuro e do sistema, um a cada clique. */
export function AlternarTema() {
  const { tema, mudarTema } = useTema()
  const { nome, icone: Icone, proximo } = OPCOES[tema]
  const descricao = `Tema ${nome}. Mudar para tema ${OPCOES[proximo].nome}.`

  return (
    <button
      type="button"
      onClick={() => mudarTema(proximo)}
      aria-label={descricao}
      title={descricao}
      className="rounded-md p-2 text-texto hover:bg-realce"
    >
      <Icone aria-hidden className="size-5" />
    </button>
  )
}

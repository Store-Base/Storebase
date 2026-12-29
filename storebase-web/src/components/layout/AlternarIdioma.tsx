import { Globe } from 'lucide-react'
import { useIdioma } from '../../hooks/useIdioma'
import { IDIOMAS, type Idioma } from '../../utils/idioma'

/** Alterna o idioma da interface (PT, EN, ES). A escolha segue o login do funcionário. */
export function AlternarIdioma() {
  const { idioma, mudarIdioma, tForaFiscal } = useIdioma()
  const atual = IDIOMAS.find((item) => item.valor === idioma) ?? IDIOMAS[0]
  const proximo = IDIOMAS[(IDIOMAS.indexOf(atual) + 1) % IDIOMAS.length]
  const rotulo = `${tForaFiscal('Idioma')}: ${atual.texto} (${proximo.sigla})`

  return (
    <button
      type="button"
      onClick={() => mudarIdioma(proximo.valor as Idioma)}
      aria-label={rotulo}
      title={rotulo}
      className="inline-flex items-center gap-1 rounded-md px-2 py-2 text-xs font-semibold text-texto hover:bg-realce"
    >
      <Globe aria-hidden className="size-4" />
      <span>{atual.sigla}</span>
    </button>
  )
}

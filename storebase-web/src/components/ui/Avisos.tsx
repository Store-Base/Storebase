import { type CSSProperties, useEffect } from 'react'
import { Toaster } from 'sonner'
import { useTema } from '../../hooks/useTema'
import { ID_AVISOS, trazerAvisosParaFrente } from '../../utils/avisos'

// As cores padrão do sonner não chegam a 4,5:1 de contraste.
const CORES = Object.fromEntries(
  [
    ['success', 'sucesso'],
    ['error', 'erro'],
    ['warning', 'aviso'],
    ['info', 'info'],
  ].flatMap(([tipo, tom]) => [
    [`--${tipo}-bg`, `var(--${tom}-fundo)`],
    [`--${tipo}-border`, `var(--${tom}-texto)`],
    [`--${tipo}-text`, `var(--${tom}-texto)`],
  ]),
) as CSSProperties

/** Avisos do sonner. Montado uma vez só, no App. */
export function Avisos() {
  const { escuro } = useTema()
  useEffect(trazerAvisosParaFrente, [])

  return (
    <div
      id={ID_AVISOS}
      popover="manual"
      className="m-0 size-0 overflow-visible border-0 bg-transparent p-0"
    >
      <Toaster
        richColors
        theme={escuro ? 'dark' : 'light'}
        position="bottom-right"
        style={CORES}
        containerAriaLabel="Avisos"
      />
    </div>
  )
}

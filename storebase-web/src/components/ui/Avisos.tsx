import { useEffect } from 'react'
import { Toaster } from 'sonner'
import { ID_AVISOS, trazerAvisosParaFrente } from '../../utils/avisos'

/** Avisos do sonner. Montado uma vez só, no App. */
export function Avisos() {
  useEffect(trazerAvisosParaFrente, [])

  return (
    <div
      id={ID_AVISOS}
      popover="manual"
      className="m-0 size-0 overflow-visible border-0 bg-transparent p-0"
    >
      <Toaster richColors position="bottom-right" containerAriaLabel="Avisos" />
    </div>
  )
}

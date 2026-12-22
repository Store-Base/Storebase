import { LoaderCircle } from 'lucide-react'
import type { ComponentProps } from 'react'

const VARIANTES = {
  primario: 'bg-primaria text-white hover:bg-primaria-forte',
  secundario: 'border border-borda-campo bg-superficie text-texto hover:bg-realce',
  perigo: 'bg-perigo text-white hover:bg-perigo-forte',
  discreto: 'text-texto hover:bg-realce',
}

interface BotaoProps extends ComponentProps<'button'> {
  variante?: keyof typeof VARIANTES
  /** Mostra o indicador e impede um segundo clique. */
  carregando?: boolean
}

export function Botao({
  variante = 'primario',
  carregando = false,
  type = 'button',
  disabled,
  className = '',
  children,
  ...resto
}: BotaoProps) {
  return (
    <button
      type={type}
      disabled={disabled || carregando}
      aria-busy={carregando || undefined}
      className={`inline-flex min-h-10 items-center justify-center gap-2 rounded-md px-4 py-2 text-sm font-medium transition-colors disabled:pointer-events-none disabled:opacity-60 ${VARIANTES[variante]} ${className}`}
      {...resto}
    >
      {carregando && <LoaderCircle aria-hidden className="size-4 animate-spin" />}
      {children}
    </button>
  )
}

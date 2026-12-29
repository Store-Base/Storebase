import type { ReactNode } from 'react'
import { useIdioma } from '../../hooks/useIdioma'

interface CartaoProps {
  titulo?: string
  /** Botões ou links à direita do título. */
  acoes?: ReactNode
  children: ReactNode
  className?: string
}

export function Cartao({ titulo, acoes, children, className = '' }: CartaoProps) {
  const { t } = useIdioma()
  return (
    <section
      className={`rounded-lg border border-borda bg-superficie p-5 shadow-sm ${className}`}
    >
      {(titulo || acoes) && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
          {titulo && <h2 className="text-base font-semibold">{t(titulo)}</h2>}
          {acoes}
        </div>
      )}
      {children}
    </section>
  )
}

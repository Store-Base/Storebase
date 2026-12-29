import type { ReactNode } from 'react'
import { useIdioma } from '../../hooks/useIdioma'

const TONS = {
  neutro: 'bg-realce text-texto',
  sucesso: 'bg-sucesso-fundo text-sucesso-texto',
  aviso: 'bg-aviso-fundo text-aviso-texto',
  erro: 'bg-erro-fundo text-erro-texto',
  info: 'bg-info-fundo text-info-texto',
  roxo: 'bg-roxo-fundo text-roxo-texto',
}

export type TomEtiqueta = keyof typeof TONS

export function Etiqueta({ tom = 'neutro', children }: { tom?: TomEtiqueta; children: ReactNode }) {
  const { t } = useIdioma()
  return (
    <span
      className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${TONS[tom]}`}
    >
      {typeof children === 'string' ? t(children) : children}
    </span>
  )
}

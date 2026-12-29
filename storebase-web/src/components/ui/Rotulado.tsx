import type { ReactNode } from 'react'
import { useIdioma } from '../../hooks/useIdioma'
import type { RotuladoProps } from './controle'

/** Rótulo, controle e mensagem. Base do Campo e da Selecao. */
export function Rotulado({
  id,
  rotulo,
  erro,
  dica,
  obrigatorio,
  children,
}: RotuladoProps & { id: string; obrigatorio?: boolean; children: ReactNode }) {
  const { t } = useIdioma()
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="text-sm font-medium">
        {t(rotulo)}
        {obrigatorio && (
          <span aria-hidden className="text-erro-texto">
            {' '}
            *
          </span>
        )}
      </label>
      {children}
      {erro ? (
        <p id={`${id}-erro`} role="alert" className="text-sm text-erro-texto">
          {t(erro)}
        </p>
      ) : (
        dica && (
          <p id={`${id}-dica`} className="text-sm text-texto-suave">
            {t(dica)}
          </p>
        )
      )}
    </div>
  )
}

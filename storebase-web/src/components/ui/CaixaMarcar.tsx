import { type ComponentProps, useId } from 'react'
import { useIdioma } from '../../hooks/useIdioma'

interface CaixaMarcarProps extends Omit<ComponentProps<'input'>, 'type'> {
  rotulo: string
  dica?: string
}

export function CaixaMarcar({ rotulo, dica, id, className = '', ...resto }: CaixaMarcarProps) {
  const idGerado = useId()
  const idCampo = id ?? idGerado
  const { t } = useIdioma()
  return (
    <div>
      <label
        htmlFor={idCampo}
        className={`inline-flex min-h-10 cursor-pointer items-center gap-2 text-sm font-medium ${className}`}
      >
        <input
          id={idCampo}
          type="checkbox"
          className="size-4 shrink-0 accent-primaria"
          aria-describedby={dica ? `${idCampo}-dica` : undefined}
          {...resto}
        />
        {t(rotulo)}
      </label>
      {dica && (
        <p id={`${idCampo}-dica`} className="text-sm text-texto-suave">
          {t(dica)}
        </p>
      )}
    </div>
  )
}

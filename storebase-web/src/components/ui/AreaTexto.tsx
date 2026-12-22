import { type ComponentProps, useId } from 'react'
import { atributosDeAjuda, CLASSE_CONTROLE, type RotuladoProps } from './controle'
import { Rotulado } from './Rotulado'

interface AreaTextoProps extends ComponentProps<'textarea'>, RotuladoProps {}

export function AreaTexto({ rotulo, erro, dica, id, className = '', ...resto }: AreaTextoProps) {
  const idGerado = useId()
  const idCampo = id ?? idGerado
  return (
    <Rotulado id={idCampo} rotulo={rotulo} erro={erro} dica={dica} obrigatorio={resto.required}>
      <textarea
        id={idCampo}
        rows={3}
        className={`${CLASSE_CONTROLE} ${className}`}
        {...atributosDeAjuda(idCampo, { erro, dica })}
        {...resto}
      />
    </Rotulado>
  )
}

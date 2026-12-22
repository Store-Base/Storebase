import { type ComponentProps, type ReactNode, useId } from 'react'
import { atributosDeAjuda, CLASSE_CONTROLE, type RotuladoProps } from './controle'
import { Rotulado } from './Rotulado'

interface CampoProps extends ComponentProps<'input'>, RotuladoProps {
  /** Botão dentro do campo, à direita, como o de mostrar a senha. */
  acao?: ReactNode
}

export function Campo({ rotulo, erro, dica, acao, id, className = '', ...resto }: CampoProps) {
  const idGerado = useId()
  const idCampo = id ?? idGerado
  return (
    <Rotulado id={idCampo} rotulo={rotulo} erro={erro} dica={dica} obrigatorio={resto.required}>
      <div className="relative">
        <input
          id={idCampo}
          className={`${CLASSE_CONTROLE} ${acao ? 'pr-11' : ''} ${className}`}
          {...atributosDeAjuda(idCampo, { erro, dica })}
          {...resto}
        />
        {acao && <div className="absolute inset-y-0 right-0 flex items-center pr-1">{acao}</div>}
      </div>
    </Rotulado>
  )
}

import { type ComponentProps, useId } from 'react'
import { atributosDeAjuda, CLASSE_CONTROLE, type RotuladoProps } from './controle'
import { Rotulado } from './Rotulado'

interface SelecaoProps extends ComponentProps<'select'>, RotuladoProps {
  opcoes: { valor: string; texto: string }[]
  /** Primeira opção, de valor vazio, como "Todas" ou "Escolha uma opção". */
  textoVazio?: string
}

export function Selecao({
  rotulo,
  erro,
  dica,
  opcoes,
  textoVazio,
  id,
  className = '',
  ...resto
}: SelecaoProps) {
  const idGerado = useId()
  const idCampo = id ?? idGerado
  return (
    <Rotulado id={idCampo} rotulo={rotulo} erro={erro} dica={dica} obrigatorio={resto.required}>
      <select
        id={idCampo}
        className={`${CLASSE_CONTROLE} ${className}`}
        {...atributosDeAjuda(idCampo, { erro, dica })}
        {...resto}
      >
        {textoVazio !== undefined && <option value="">{textoVazio}</option>}
        {opcoes.map((opcao) => (
          <option key={opcao.valor} value={opcao.valor}>
            {opcao.texto}
          </option>
        ))}
      </select>
    </Rotulado>
  )
}

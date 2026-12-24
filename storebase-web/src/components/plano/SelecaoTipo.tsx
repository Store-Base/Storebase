import { useConsulta } from '../../hooks/useConsulta'
import { listarPlano } from '../../services/plano'
import { opcoesDeTipo } from '../../utils/plano'
import { Selecao } from '../ui'

interface SelecaoTipoProps {
  valor: number | null
  aoMudar: (valor: number | null) => void
  rotulo?: string
  /** O que vale sem escolha. */
  textoVazio?: string
  dica?: string
  required?: boolean
  erro?: string
}

/** O tipo do plano de contas, para o DRE. */
export function SelecaoTipo({
  valor,
  aoMudar,
  rotulo = 'Tipo (plano de contas)',
  textoVazio = 'Automático',
  ...resto
}: SelecaoTipoProps) {
  const { dados } = useConsulta(listarPlano)
  return (
    <Selecao
      rotulo={rotulo}
      textoVazio={textoVazio}
      opcoes={opcoesDeTipo(dados ?? [], valor)}
      value={valor === null ? '' : String(valor)}
      onChange={(evento) => aoMudar(Number(evento.target.value) || null)}
      {...resto}
    />
  )
}

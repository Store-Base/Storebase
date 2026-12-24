import type { TipoEscolhido } from '../../types/plano'
import { Campo } from '../ui'
import { SelecaoTipo } from './SelecaoTipo'

/** Tipo e mês no DRE, nos lançamentos feitos à mão. */
export function CamposDoTipo({
  valor,
  aoMudar,
  padraoDoMes,
}: {
  valor: TipoEscolhido
  aoMudar: (valor: TipoEscolhido) => void
  padraoDoMes: string
}) {
  return (
    <div className="grid items-start gap-4 sm:grid-cols-2">
      <SelecaoTipo
        valor={valor.planoContaId}
        aoMudar={(planoContaId) => aoMudar({ ...valor, planoContaId })}
      />
      <Campo
        rotulo="Mês no DRE"
        type="month"
        dica={`Em branco: ${padraoDoMes}.`}
        value={valor.competencia}
        onChange={(evento) => aoMudar({ ...valor, competencia: evento.target.value })}
      />
    </div>
  )
}

import type { Periodo } from '../../types'
import { Campo } from './Campo'

/** Campos De e Até. O erro das datas vem de erroPeriodo, em utils/datas. */
export function DatasPeriodo({
  periodo,
  aoMudar,
}: {
  periodo: Periodo
  aoMudar: (periodo: Periodo) => void
}) {
  return (
    <div className="flex flex-wrap gap-4">
      <Campo
        rotulo="De"
        type="date"
        value={periodo.dataInicio}
        onChange={(evento) => aoMudar({ ...periodo, dataInicio: evento.target.value })}
      />
      <Campo
        rotulo="Até"
        type="date"
        value={periodo.dataFim}
        onChange={(evento) => aoMudar({ ...periodo, dataFim: evento.target.value })}
      />
    </div>
  )
}

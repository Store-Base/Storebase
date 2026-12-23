import { TriangleAlert } from 'lucide-react'
import type { SimulacaoTributos } from '../../types'
import { textoForaDoTotal } from '../../utils/fiscal'
import { TabelaTributos, TotaisTributos } from './TabelaTributos'

interface DetalheImpostosProps {
  simulacao: SimulacaoTributos
  /** Os valores são de antes da última mudança. */
  calculando: boolean
}

/** Avisos e impostos de cada item, iguais na venda aberta e no orçamento. */
export function DetalheImpostos({ simulacao, calculando }: DetalheImpostosProps) {
  const { avisos, itens, totais, inicioCobranca } = simulacao
  return (
    <>
      {avisos.length > 0 && (
        <div className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
          <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
          <ul className="flex flex-col gap-1">
            {avisos.map((aviso) => (
              <li key={aviso}>{aviso}</li>
            ))}
          </ul>
        </div>
      )}
      {totais && (
        <div className={`flex flex-col gap-4 ${calculando ? 'opacity-60' : ''}`}>
          <TabelaTributos itens={itens} />
          <TotaisTributos itens={itens} />
          <p className="text-sm text-texto-suave">{textoForaDoTotal(inicioCobranca)}</p>
        </div>
      )}
    </>
  )
}

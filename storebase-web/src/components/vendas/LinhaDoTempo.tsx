import { useCallback } from 'react'
import { buscarLinhaDoTempo } from '../../services/vendas'
import { Passos } from '../historico/Passos'

/** A história da venda, do orçamento ao pagamento e à devolução. */
export function LinhaDoTempo({ vendaId }: { vendaId: number }) {
  const consultar = useCallback(() => buscarLinhaDoTempo(vendaId), [vendaId])
  return <Passos consultar={consultar} />
}

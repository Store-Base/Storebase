import {
  Ban,
  CircleDollarSign,
  Clock,
  FileText,
  type LucideIcon,
  Receipt,
  ReceiptText,
  RotateCcw,
  ShoppingCart,
  Undo2,
  Wrench,
} from 'lucide-react'
import { useCallback } from 'react'
import { buscarLinhaDoTempo } from '../../services/vendas'
import type { EventoVenda } from '../../types'
import { formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { ResultadoConsulta } from '../ui'

const ICONES: Record<EventoVenda['tipo'], LucideIcon> = {
  ORCAMENTO: FileText,
  ORDEM: Wrench,
  VENDA: ShoppingCart,
  CONTA: ReceiptText,
  FATURA: ReceiptText,
  PAGAMENTO: CircleDollarSign,
  ESTORNO: RotateCcw,
  DEVOLUCAO: Undo2,
  NOTA: Receipt,
  CANCELAMENTO: Ban,
  PENDENTE: Clock,
}

/** A história da venda, do orçamento ao pagamento e à devolução. */
export function LinhaDoTempo({ vendaId }: { vendaId: number }) {
  const consultar = useCallback(() => buscarLinhaDoTempo(vendaId), [vendaId])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(eventos) => (
        <ol className="flex flex-col">
          {eventos.map((evento, posicao) => {
            const Icone = ICONES[evento.tipo]
            return (
              <li key={posicao} className="flex gap-3">
                <div aria-hidden className="flex flex-col items-center">
                  <span className="rounded-full border border-borda bg-rebaixado p-1.5">
                    <Icone className="size-4" />
                  </span>
                  {posicao < eventos.length - 1 && <span className="w-px flex-1 bg-borda" />}
                </div>
                <div className="min-w-0 flex-1 pb-4 text-sm">
                  <p className="flex flex-wrap justify-between gap-x-4">
                    <span className="font-medium">{evento.titulo}</span>
                    {evento.valor !== null && (
                      <span className="tabular-nums">{formatarMoeda(evento.valor)}</span>
                    )}
                  </p>
                  <p className="text-texto-suave">
                    {[
                      // O que ainda está em aberto não tem data própria.
                      evento.tipo !== 'PENDENTE' &&
                        (evento.temHora ? formatarDataHora : formatarData)(evento.data),
                      evento.funcionario,
                      evento.detalhe,
                    ]
                      .filter(Boolean)
                      .join(' · ')}
                  </p>
                </div>
              </li>
            )
          })}
        </ol>
      )}
    </ResultadoConsulta>
  )
}

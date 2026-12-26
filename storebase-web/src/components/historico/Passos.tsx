import {
  Ban,
  CircleDollarSign,
  Clock,
  FileText,
  type LucideIcon,
  Mail,
  PackageCheck,
  Pencil,
  Plus,
  Receipt,
  ReceiptText,
  RotateCcw,
  ShoppingCart,
  Trash2,
  Undo2,
  Wrench,
} from 'lucide-react'
import type { EventoVenda } from '../../types'
import { formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { ResultadoConsulta, Vazio } from '../ui'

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
  CADASTRO: Plus,
  ALTERACAO: Pencil,
  EXCLUSAO: Trash2,
  ENVIO: Mail,
  RETIRADA: PackageCheck,
}

/** Os passos de uma linha do tempo, com quem fez cada um. */
export function Passos({ consultar }: { consultar: () => Promise<EventoVenda[]> }) {
  return (
    <ResultadoConsulta consultar={consultar}>
      {(eventos) => (
        <ol className="flex flex-col">
          {eventos.length === 0 && <Vazio titulo="Nada registrado ainda" />}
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

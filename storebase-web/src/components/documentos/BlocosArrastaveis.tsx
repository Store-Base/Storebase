import { closestCenter, DndContext, type DragEndEvent, KeyboardSensor, PointerSensor, useSensor, useSensors } from '@dnd-kit/core'
import {
  arrayMove,
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { ArrowDown, ArrowUp, GripVertical } from 'lucide-react'
import type { Bloco } from '../../types'
import { BotaoIcone, CaixaMarcar } from '../ui'

const NOME_BLOCO: Record<Bloco, string> = {
  DADOS: 'Dados (data, cliente, pagamento)',
  ITENS: 'Itens',
  TOTAIS: 'Totais',
  TRIBUTOS: 'Tributos',
  OBSERVACOES: 'Observações',
  MENSAGEM: 'Mensagem',
  ASSINATURA: 'Assinatura do cliente',
}
const SEMPRE: Bloco[] = ['ITENS', 'TOTAIS']

interface BlocosProps {
  blocos: Bloco[]
  ocultos: string[]
  aoOrdenar: (blocos: Bloco[]) => void
  aoMostrar: (bloco: Bloco, visivel: boolean) => void
}

/** As partes do documento, arrastadas pela alça. As setas fazem o mesmo, para quem não arrasta. */
export function BlocosArrastaveis({ blocos, ocultos, aoOrdenar, aoMostrar }: BlocosProps) {
  const sensores = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 4 } }),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )

  function soltar({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) return
    aoOrdenar(arrayMove(blocos, blocos.indexOf(active.id as Bloco), blocos.indexOf(over.id as Bloco)))
  }

  return (
    <DndContext sensors={sensores} collisionDetection={closestCenter} onDragEnd={soltar}>
      <SortableContext items={blocos} strategy={verticalListSortingStrategy}>
        <ul className="flex flex-col divide-y divide-borda rounded-md border border-borda">
          {blocos.map((bloco, indice) => (
            <Item
              key={bloco}
              bloco={bloco}
              visivel={!ocultos.includes(bloco)}
              primeiro={indice === 0}
              ultimo={indice === blocos.length - 1}
              aoMover={(passo) => aoOrdenar(arrayMove(blocos, indice, indice + passo))}
              aoMostrar={(visivel) => aoMostrar(bloco, visivel)}
            />
          ))}
        </ul>
      </SortableContext>
    </DndContext>
  )
}

function Item({
  bloco,
  visivel,
  primeiro,
  ultimo,
  aoMover,
  aoMostrar,
}: {
  bloco: Bloco
  visivel: boolean
  primeiro: boolean
  ultimo: boolean
  aoMover: (passo: -1 | 1) => void
  aoMostrar: (visivel: boolean) => void
}) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({ id: bloco })
  const nome = NOME_BLOCO[bloco]

  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Translate.toString(transform), transition }}
      className={`flex items-center gap-2 bg-superficie px-2 py-1 ${isDragging ? 'relative z-10 shadow-lg' : ''}`}
    >
      <button
        type="button"
        {...attributes}
        {...listeners}
        aria-label={`Arrastar: ${nome}`}
        className="cursor-grab touch-none rounded-md p-2 text-texto-suave hover:bg-realce"
      >
        <GripVertical aria-hidden className="size-4" />
      </button>
      <span className="flex-1">
        {SEMPRE.includes(bloco) ? (
          <span className="text-sm font-medium">{nome} (sempre)</span>
        ) : (
          <CaixaMarcar rotulo={nome} checked={visivel} onChange={(evento) => aoMostrar(evento.target.checked)} />
        )}
      </span>
      <span className="flex gap-1">
        <BotaoIcone icone={ArrowUp} dica="Subir" alvo={nome} disabled={primeiro} onClick={() => aoMover(-1)} />
        <BotaoIcone icone={ArrowDown} dica="Descer" alvo={nome} disabled={ultimo} onClick={() => aoMover(1)} />
      </span>
    </li>
  )
}

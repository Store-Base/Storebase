import {
  DndContext,
  type DragEndEvent,
  KeyboardSensor,
  PointerSensor,
  useDraggable,
  useDroppable,
  useSensor,
  useSensors,
} from '@dnd-kit/core'
import { Eye, GripVertical } from 'lucide-react'
import type { EtapaOrdem, OrdemServico } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { etapaDa, PRIORIDADES } from '../../utils/ordem'
import { CLASSE_CONTROLE } from '../ui/controle'
import { BotaoIcone, Etiqueta } from '../ui'

interface QuadroProps {
  ordens: OrdemServico[]
  etapas: EtapaOrdem[]
  ocupado: boolean
  aoMover: (ordem: OrdemServico, etapaId: number) => void
  aoAbrir: (ordem: OrdemServico) => void
}

/** As ordens em aberto, uma coluna por etapa. */
export function QuadroDeOrdens({ ordens, etapas, ocupado, aoMover, aoAbrir }: QuadroProps) {
  const sensores = useSensors(
    // Um pequeno arrasto separa o clique do movimento.
    useSensor(PointerSensor, { activationConstraint: { distance: 6 } }),
    useSensor(KeyboardSensor),
  )

  function soltar({ active, over }: DragEndEvent) {
    const ordem = ordens.find((o) => o.id === active.id)
    if (ordem && over && etapaDa(ordem, etapas)?.id !== over.id) aoMover(ordem, Number(over.id))
  }

  return (
    <DndContext sensors={sensores} onDragEnd={soltar}>
      <div className="flex gap-3 overflow-x-auto pb-2">
        {etapas.map((etapa) => (
          <Coluna key={etapa.id} etapa={etapa} quantas={ordens.filter((o) => etapaDa(o, etapas)?.id === etapa.id).length}>
            {ordens
              .filter((o) => etapaDa(o, etapas)?.id === etapa.id)
              .map((ordem) => (
                <Cartao
                  key={ordem.id}
                  ordem={ordem}
                  etapas={etapas}
                  ocupado={ocupado}
                  aoMover={aoMover}
                  aoAbrir={aoAbrir}
                />
              ))}
          </Coluna>
        ))}
      </div>
    </DndContext>
  )
}

function Coluna({ etapa, quantas, children }: { etapa: EtapaOrdem; quantas: number; children: React.ReactNode }) {
  const { setNodeRef, isOver } = useDroppable({ id: etapa.id })
  return (
    <section
      ref={setNodeRef}
      aria-label={etapa.nome}
      className={`flex w-64 shrink-0 flex-col gap-2 rounded-lg border p-2 ${isOver ? 'border-destaque' : 'border-borda'} bg-rebaixado`}
    >
      <h3 className="flex justify-between px-1 text-sm font-semibold">
        {etapa.nome}
        <span className="text-texto-suave">{quantas}</span>
      </h3>
      {children}
    </section>
  )
}

type CartaoProps = Omit<QuadroProps, 'ordens'> & { ordem: OrdemServico }

function Cartao({ ordem, etapas, ocupado, aoMover, aoAbrir }: CartaoProps) {
  const { attributes, listeners, setNodeRef, transform, isDragging } = useDraggable({ id: ordem.id })
  const alvo = `ordem ${formatarCodigo(ordem.id)}`
  const { prioridade } = ordem.detalhes
  return (
    <article
      ref={setNodeRef}
      aria-label={alvo}
      style={transform ? { transform: `translate(${transform.x}px, ${transform.y}px)` } : undefined}
      className={`flex flex-col gap-1 rounded-md border border-borda bg-superficie p-2 text-sm ${isDragging ? 'relative z-10 shadow-lg' : ''}`}
    >
      <div className="flex items-center justify-between gap-1">
        <button
          type="button"
          aria-label={`Arrastar ${alvo}`}
          className="cursor-grab touch-none rounded p-1 text-texto-suave hover:bg-realce"
          {...attributes}
          {...listeners}
        >
          <GripVertical aria-hidden className="size-4" />
        </button>
        <span className="flex-1 tabular-nums">{formatarCodigo(ordem.id)}</span>
        {(prioridade === 'ALTA' || prioridade === 'URGENTE') && (
          <Etiqueta tom={prioridade === 'URGENTE' ? 'erro' : 'aviso'}>{PRIORIDADES[prioridade]}</Etiqueta>
        )}
        <BotaoIcone icone={Eye} dica="Abrir" alvo={alvo} onClick={() => aoAbrir(ordem)} />
      </div>
      <strong>{ordem.equipamento}</strong>
      <span>{ordem.cliente}</span>
      <span className="flex justify-between text-texto-suave">
        <span>{ordem.previsao ? formatarData(ordem.previsao) : 'Sem previsão'}</span>
        <span className="tabular-nums">{formatarMoeda(ordem.total)}</span>
      </span>
      {ordem.tecnico && <span className="text-texto-suave">{ordem.tecnico}</span>}
      <select
        aria-label={`Etapa da ${alvo}`}
        className={CLASSE_CONTROLE}
        value={etapaDa(ordem, etapas)?.id ?? ''}
        disabled={ocupado}
        onChange={(e) => aoMover(ordem, Number(e.target.value))}
      >
        {etapas.map((e) => (
          <option key={e.id} value={e.id}>
            {e.nome}
          </option>
        ))}
      </select>
    </article>
  )
}

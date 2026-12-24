import {
  closestCorners,
  DndContext,
  type DragEndEvent,
  type DragOverEvent,
  DragOverlay,
  type DragStartEvent,
  KeyboardSensor,
  MouseSensor,
  TouchSensor,
  useDroppable,
  useSensor,
  useSensors,
} from '@dnd-kit/core'
import {
  arrayMove,
  horizontalListSortingStrategy,
  SortableContext,
  sortableKeyboardCoordinates,
  useSortable,
  verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { GripVertical, Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import type { CartaoTarefa, Coluna, EtiquetaQuadro } from '../../types/quadro'
import { CartaoResumo } from './CartaoResumo'

interface Props {
  colunas: Coluna[]
  cartoes: CartaoTarefa[]
  etiquetas: EtiquetaQuadro[]
  /** Só o administrador muda a ordem das colunas. */
  moverColunas: boolean
  aoAbrir: (id: number) => void
  aoMover: (id: number, colunaId: number, antesDe: number | null) => void
  aoOrdenar: (ids: number[]) => void
  aoCriar: (colunaId: number, titulo: string) => Promise<boolean>
  /** Avisa que há um cartão na mão, para a tela não se atualizar no meio. */
  aoArrastar: (arrastando: boolean) => void
}

const idColuna = (id: number) => `coluna-${id}`

/** As colunas do quadro. Os cartões e as colunas são arrastados com o mouse, o dedo ou o teclado. */
export function Colunas(props: Props) {
  const { colunas, cartoes, etiquetas, moverColunas, aoAbrir, aoMover, aoOrdenar, aoCriar, aoArrastar } = props
  /** Enquanto arrasta, a ordem provisória; fora disso, nula. */
  const [provisorio, setProvisorio] = useState<CartaoTarefa[] | null>(null)
  const [naMao, setNaMao] = useState<number | null>(null)
  const sensores = useSensors(
    useSensor(MouseSensor, { activationConstraint: { distance: 6 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 200, tolerance: 8 } }),
    // Enter abre o cartão; o espaço pega e solta.
    useSensor(KeyboardSensor, {
      coordinateGetter: sortableKeyboardCoordinates,
      keyboardCodes: { start: ['Space'], cancel: ['Escape'], end: ['Space'] },
    }),
  )
  const lista = provisorio ?? cartoes
  const destino = (over: string | number) =>
    typeof over === 'string'
      ? Number(over.replace('coluna-', ''))
      : lista.find((c) => c.id === over)?.colunaId

  function pegar({ active }: DragStartEvent) {
    aoArrastar(true)
    if (typeof active.id === 'number') {
      setNaMao(active.id)
      setProvisorio(cartoes)
    }
  }

  function passar({ active, over }: DragOverEvent) {
    if (!over || typeof active.id !== 'number') return
    const coluna = destino(over.id)
    const atual = lista.find((c) => c.id === active.id)
    if (!atual || coluna === undefined || atual.colunaId === coluna) return
    const sem = lista.filter((c) => c.id !== active.id)
    const posicao = typeof over.id === 'number' ? sem.findIndex((c) => c.id === over.id) : sem.length
    sem.splice(posicao < 0 ? sem.length : posicao, 0, { ...atual, colunaId: coluna })
    setProvisorio(sem)
  }

  function soltar({ active, over }: DragEndEvent) {
    aoArrastar(false)
    setNaMao(null)
    setProvisorio(null)
    if (!over) return
    if (typeof active.id === 'string') {
      const de = colunas.findIndex((c) => idColuna(c.id) === active.id)
      const para = colunas.findIndex((c) => c.id === destino(over.id))
      if (de >= 0 && para >= 0 && de !== para) aoOrdenar(arrayMove(colunas, de, para).map((c) => c.id))
      return
    }
    let nova = lista
    if (typeof over.id === 'number' && over.id !== active.id) {
      const de = lista.findIndex((c) => c.id === active.id)
      const para = lista.findIndex((c) => c.id === over.id)
      nova = arrayMove(lista, de, para)
    }
    const movido = nova.find((c) => c.id === active.id)
    const antes = cartoes.find((c) => c.id === active.id)
    if (!movido || !antes) return
    const daColuna = nova.filter((c) => c.colunaId === movido.colunaId)
    const seguinte = daColuna[daColuna.findIndex((c) => c.id === movido.id) + 1]?.id ?? null
    const eraSeguinte = cartoes.filter((c) => c.colunaId === antes.colunaId)
    const antigo = eraSeguinte[eraSeguinte.findIndex((c) => c.id === antes.id) + 1]?.id ?? null
    if (movido.colunaId !== antes.colunaId || seguinte !== antigo) {
      aoMover(movido.id, movido.colunaId, seguinte)
    }
  }

  const cartaoNaMao = lista.find((c) => c.id === naMao)
  const nomeDe = (id: string | number) =>
    typeof id === 'string'
      ? `coluna ${colunas.find((c) => idColuna(c.id) === id)?.nome ?? ''}`
      : (lista.find((c) => c.id === id)?.titulo ?? 'cartão')

  return (
    <DndContext
      sensors={sensores}
      collisionDetection={closestCorners}
      onDragStart={pegar}
      onDragOver={passar}
      onDragEnd={soltar}
      onDragCancel={() => {
        aoArrastar(false)
        setNaMao(null)
        setProvisorio(null)
      }}
      accessibility={{
        screenReaderInstructions: {
          draggable: 'Aperte espaço para pegar, use as setas para mover e espaço de novo para soltar. Esc cancela.',
        },
        announcements: {
          onDragStart: ({ active }) => `Pegou ${nomeDe(active.id)}.`,
          onDragOver: ({ active, over }) => (over ? `${nomeDe(active.id)} sobre ${nomeDe(over.id)}.` : undefined),
          onDragEnd: ({ active, over }) =>
            over ? `${nomeDe(active.id)} solto sobre ${nomeDe(over.id)}.` : `${nomeDe(active.id)} solto.`,
          onDragCancel: ({ active }) => `Cancelado. ${nomeDe(active.id)} voltou ao lugar.`,
        },
      }}
    >
      <div className="flex snap-x gap-3 overflow-x-auto pb-3">
        <SortableContext items={colunas.map((c) => idColuna(c.id))} strategy={horizontalListSortingStrategy}>
          {colunas.map((coluna) => (
            <ColunaDoQuadro
              key={coluna.id}
              coluna={coluna}
              cartoes={lista.filter((c) => c.colunaId === coluna.id)}
              etiquetas={etiquetas}
              movel={moverColunas}
              aoAbrir={aoAbrir}
              aoCriar={aoCriar}
            />
          ))}
        </SortableContext>
      </div>
      <DragOverlay>
        {cartaoNaMao && (
          <div className="rotate-2 cursor-grabbing rounded-md border border-destaque bg-superficie p-3 shadow-xl">
            <CartaoResumo cartao={cartaoNaMao} etiquetas={etiquetas} />
          </div>
        )}
      </DragOverlay>
    </DndContext>
  )
}

function ColunaDoQuadro({
  coluna,
  cartoes,
  etiquetas,
  movel,
  aoAbrir,
  aoCriar,
}: {
  coluna: Coluna
  cartoes: CartaoTarefa[]
  etiquetas: EtiquetaQuadro[]
  movel: boolean
  aoAbrir: (id: number) => void
  aoCriar: Props['aoCriar']
}) {
  const sortable = useSortable({ id: idColuna(coluna.id), disabled: { draggable: !movel } })
  const { setNodeRef: soltarAqui } = useDroppable({ id: idColuna(coluna.id) })
  const [novo, setNovo] = useState<string | null>(null)
  const cheia = coluna.limite !== null && cartoes.length >= coluna.limite

  async function criar(evento: FormEvent) {
    evento.preventDefault()
    if (novo?.trim() && (await aoCriar(coluna.id, novo))) setNovo('')
  }

  return (
    <section
      ref={sortable.setNodeRef}
      aria-label={`Coluna ${coluna.nome}`}
      style={{ transform: CSS.Translate.toString(sortable.transform), transition: sortable.transition }}
      className={`flex w-[82vw] shrink-0 snap-start flex-col rounded-lg border border-borda bg-rebaixado sm:w-72 ${
        sortable.isDragging ? 'opacity-60' : ''
      }`}
    >
      <header className="flex items-center gap-2 rounded-t-lg border-t-4 px-3 py-2" style={{ borderColor: coluna.cor }}>
        {movel && (
          <button
            type="button"
            ref={sortable.setActivatorNodeRef}
            {...sortable.attributes}
            {...sortable.listeners}
            aria-label={`Mudar a coluna ${coluna.nome} de lugar`}
            className="cursor-grab touch-none text-texto-suave"
          >
            <GripVertical aria-hidden className="size-4" />
          </button>
        )}
        <h2 className="min-w-0 flex-1 truncate text-sm font-semibold">{coluna.nome}</h2>
        <span
          className={`rounded-full px-2 text-xs font-semibold ${cheia ? 'bg-aviso-fundo text-aviso-texto' : 'bg-realce'}`}
          title={coluna.limite ? `Limite de ${coluna.limite} cartões` : undefined}
        >
          {cartoes.length}
          {coluna.limite ? `/${coluna.limite}` : ''}
        </span>
      </header>
      <div ref={soltarAqui} className="flex max-h-[62vh] min-h-24 flex-col gap-2 overflow-y-auto p-2">
        <SortableContext items={cartoes.map((c) => c.id)} strategy={verticalListSortingStrategy}>
          {cartoes.map((cartao) => (
            <CartaoArrastavel key={cartao.id} cartao={cartao} etiquetas={etiquetas} aoAbrir={aoAbrir} />
          ))}
        </SortableContext>
        {cartoes.length === 0 && (
          <p className="py-4 text-center text-xs text-texto-suave">Solte um cartão aqui.</p>
        )}
      </div>
      {novo === null ? (
        <button
          type="button"
          onClick={() => setNovo('')}
          className="m-2 flex min-h-10 items-center gap-2 rounded-md px-2 text-sm text-texto-suave hover:bg-realce"
        >
          <Plus aria-hidden className="size-4" /> Cartão
        </button>
      ) : (
        <form onSubmit={(evento) => void criar(evento)} className="m-2">
          <input
            autoFocus
            aria-label={`Novo cartão em ${coluna.nome}`}
            placeholder="O que fazer? Enter para criar"
            maxLength={120}
            value={novo}
            onChange={(evento) => setNovo(evento.target.value)}
            onKeyDown={(evento) => evento.key === 'Escape' && setNovo(null)}
            onBlur={() => !novo.trim() && setNovo(null)}
            className="min-h-10 w-full rounded-md border border-borda-campo bg-superficie px-3 text-sm"
          />
        </form>
      )}
    </section>
  )
}

function CartaoArrastavel({
  cartao,
  etiquetas,
  aoAbrir,
}: {
  cartao: CartaoTarefa
  etiquetas: EtiquetaQuadro[]
  aoAbrir: (id: number) => void
}) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({ id: cartao.id })
  return (
    <div
      ref={setNodeRef}
      {...attributes}
      {...listeners}
      aria-roledescription="cartão arrastável"
      style={{ transform: CSS.Translate.toString(transform), transition }}
      onClick={() => aoAbrir(cartao.id)}
      onKeyDown={(evento) => {
        if (evento.key === 'Enter') aoAbrir(cartao.id)
        else listeners?.onKeyDown?.(evento)
      }}
      className={`cursor-pointer touch-manipulation rounded-md border border-borda bg-superficie p-3 shadow-sm select-none hover:border-destaque ${
        isDragging ? 'opacity-40' : ''
      }`}
    >
      <CartaoResumo cartao={cartao} etiquetas={etiquetas} />
    </div>
  )
}

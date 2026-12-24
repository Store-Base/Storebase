import { CalendarCheck, CalendarClock, CheckSquare, ExternalLink, MessageSquare, Paperclip } from 'lucide-react'
import type { CartaoTarefa, EtiquetaQuadro } from '../../types/quadro'
import { formatarData } from '../../utils/formatadores'
import { atrasado, hojeIso, PRIORIDADES } from '../../utils/quadro'
import { Etiqueta } from '../ui'

/** O que o cartão mostra fechado, no quadro e na lista. */
export function CartaoResumo({ cartao, etiquetas }: { cartao: CartaoTarefa; etiquetas: EtiquetaQuadro[] }) {
  const tarde = atrasado(cartao, hojeIso())
  return (
    <div className="flex min-w-0 flex-col gap-1.5 text-left">
      {cartao.etiquetas.length > 0 && (
        <div className="flex flex-wrap gap-1">
          {etiquetas
            .filter((e) => cartao.etiquetas.includes(e.id))
            .map((e) => (
              <span key={e.id} className="flex items-center gap-1 rounded bg-realce px-1.5 text-xs">
                <span aria-hidden className="size-2 rounded-full" style={{ background: e.cor }} />
                {e.nome}
              </span>
            ))}
        </div>
      )}
      <span className={`text-sm font-medium break-words ${cartao.concluida ? 'line-through' : ''}`}>
        {cartao.titulo}
      </span>
      {cartao.vinculo && <span className="truncate text-xs text-texto-suave">{cartao.vinculo}</span>}
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-texto-suave">
        {cartao.prioridade !== 'NORMAL' && (
          <Etiqueta tom={PRIORIDADES[cartao.prioridade].tom}>{PRIORIDADES[cartao.prioridade].nome}</Etiqueta>
        )}
        {cartao.data && (
          <span className={`flex items-center gap-1 ${tarde ? 'font-semibold text-erro-texto' : ''}`}>
            <CalendarClock aria-hidden className="size-3.5" />
            {formatarData(cartao.data)}
            {cartao.hora ? ` ${cartao.hora.slice(0, 5)}` : ''}
            {tarde ? ' (atrasado)' : ''}
          </span>
        )}
        {cartao.itens > 0 && (
          <Contagem icone={CheckSquare} rotulo="Itens feitos" valor={`${cartao.feitos}/${cartao.itens}`} />
        )}
        {cartao.comentarios > 0 && (
          <Contagem icone={MessageSquare} rotulo="Comentários" valor={cartao.comentarios} />
        )}
        {cartao.anexos > 0 && <Contagem icone={Paperclip} rotulo="Anexos" valor={cartao.anexos} />}
        {cartao.notion && <Contagem icone={ExternalLink} rotulo="Sincronizado com o" valor="Notion" />}
        {cartao.google && <Contagem icone={CalendarCheck} rotulo="Sincronizado com o" valor="Google" />}
        <span className="ml-auto">
          {cartao.responsavel.split(' ')[0]}
          {cartao.pessoas.length > 0 ? ` +${cartao.pessoas.length}` : ''}
        </span>
      </div>
    </div>
  )
}

function Contagem({
  icone: Icone,
  rotulo,
  valor,
}: {
  icone: typeof Paperclip
  rotulo: string
  valor: string | number
}) {
  return (
    <span className="flex items-center gap-1" title={`${rotulo} ${valor}`}>
      <Icone aria-hidden className="size-3.5" />
      <span className="sr-only">{rotulo} </span>
      {valor}
    </span>
  )
}

import { ClipboardPlus, HandCoins, MapPin, Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  abrirOrdemDaReserva,
  cobrarDeslocamento,
  excluirCompromisso,
  marcarSituacaoDoHorario,
} from '../../services/ordens'
import type { Compromisso, SituacaoHorario } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { formatarDuracao } from '../../utils/duracao'
import { linkRota } from '../../utils/mapas'
import { BotaoIcone, Confirmacao, Etiqueta, Selecao } from '../ui'

const SITUACOES: { valor: SituacaoHorario; texto: string }[] = [
  { valor: 'MARCADA', texto: 'Marcada' },
  { valor: 'CONFIRMADA', texto: 'Confirmada' },
  { valor: 'ATENDIDA', texto: 'Atendida' },
  { valor: 'FALTOU', texto: 'Cliente faltou' },
]

/** Uma linha da agenda: hora, ordem, e na visita o endereço com a rota. */
export function CartaoCompromisso({
  compromisso,
  comDia,
  comTecnico,
  podeCobrar,
  aoEditar,
  aoMudar,
}: {
  compromisso: Compromisso
  comDia?: boolean
  comTecnico?: boolean
  podeCobrar: boolean
  aoEditar: () => void
  aoMudar: () => void
}) {
  const [aExcluir, setAExcluir] = useState(false)
  const { id, ordemId, data, inicio, minutos, visita, endereco, valorDeslocamento, cobrado } = compromisso
  const reserva = ordemId === null
  const alvo = reserva ? `reserva de ${compromisso.cliente}` : `ordem ${formatarCodigo(ordemId)}`
  const encerrada = compromisso.status === 'ENTREGUE' || compromisso.status === 'CANCELADA'

  async function executar(tarefa: () => Promise<void>, texto: string) {
    try {
      await tarefa()
      toast.success(texto)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(false)
    }
  }

  return (
    <li className="flex flex-wrap items-start justify-between gap-2 rounded-md border border-borda px-3 py-2 text-sm">
      <div className="min-w-48 flex-1">
        <p className="font-medium">
          {comDia && `${formatarData(data)}, `}
          {inicio ? inicio.slice(0, 5) : 'sem hora'} · {formatarDuracao(minutos)}
          {comTecnico && ` · ${compromisso.tecnico}`}
        </p>
        <p className="flex flex-wrap items-center gap-2">
          {reserva ? <Etiqueta tom="neutro">Reserva</Etiqueta> : `${formatarCodigo(ordemId)},`}
          <span>
            {compromisso.cliente}, {compromisso.equipamento}
          </span>
        </p>
        {visita && (
          <p className="flex flex-wrap items-center gap-2">
            <Etiqueta tom="info">Visita</Etiqueta>
            <a
              className="inline-flex items-center gap-1 text-primaria underline"
              href={linkRota(endereco ?? '')}
              target="_blank"
              rel="noreferrer"
            >
              <MapPin aria-hidden className="size-4" /> {endereco}
            </a>
          </p>
        )}
        {visita && valorDeslocamento !== null && valorDeslocamento > 0 && (
          <p className="text-texto-suave">
            Deslocamento {formatarMoeda(valorDeslocamento)}
            {compromisso.km !== null && ` (${compromisso.km} km)`}
            {cobrado && ', já na ordem'}
          </p>
        )}
        {compromisso.observacao && <p className="text-texto-suave">{compromisso.observacao}</p>}
      </div>
      {!encerrada && (
        <div className="flex flex-wrap items-end gap-1">
          {reserva && (
            <Selecao
              rotulo="Situação"
              opcoes={SITUACOES}
              value={compromisso.situacao}
              onChange={(e) =>
                void executar(
                  () => marcarSituacaoDoHorario(id, e.target.value as SituacaoHorario),
                  'Situação salva.',
                )
              }
            />
          )}
          {reserva && podeCobrar && (
            <BotaoIcone
              icone={ClipboardPlus}
              dica="Abrir ordem de serviço"
              alvo={alvo}
              onClick={() =>
                void executar(async () => {
                  await abrirOrdemDaReserva(id)
                }, 'Ordem de serviço aberta.')
              }
            />
          )}
          {podeCobrar && !reserva && visita && !cobrado && !!valorDeslocamento && (
            <BotaoIcone
              icone={HandCoins}
              dica="Cobrar deslocamento na ordem"
              alvo={alvo}
              onClick={() => void executar(() => cobrarDeslocamento(id), 'Deslocamento lançado na ordem.')}
            />
          )}
          <BotaoIcone icone={Pencil} dica="Remarcar" alvo={alvo} onClick={aoEditar} />
          <BotaoIcone icone={Trash2} dica="Desmarcar" alvo={alvo} onClick={() => setAExcluir(true)} />
        </div>
      )}
      <Confirmacao
        aberto={aExcluir}
        titulo="Desmarcar"
        mensagem={`Desmarcar a ${alvo} do dia ${formatarData(data)}?`}
        textoConfirmar="Desmarcar"
        perigo
        aoCancelar={() => setAExcluir(false)}
        aoConfirmar={() => void executar(() => excluirCompromisso(id), 'Compromisso desmarcado.')}
      />
    </li>
  )
}

import { HandCoins, MapPin, Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { cobrarDeslocamento, excluirCompromisso } from '../../services/ordens'
import type { Compromisso } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { formatarDuracao } from '../../utils/duracao'
import { linkRota } from '../../utils/mapas'
import { BotaoIcone, Confirmacao, Etiqueta } from '../ui'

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
  const alvo = `ordem ${formatarCodigo(ordemId)}`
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
        <p>
          {formatarCodigo(ordemId)}, {compromisso.cliente}, {compromisso.equipamento}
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
        <div className="flex gap-1">
          {podeCobrar && visita && !cobrado && !!valorDeslocamento && (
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

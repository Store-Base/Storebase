import { ShieldAlert } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { consultarAvisosLiberacao } from '../../services/liberacoes'
import type { AvisosLiberacao } from '../../types'

const INTERVALO_MS = 30_000

/** Pedidos esperando resposta, alertas do dia e a resposta aos próprios pedidos. Sem nada disso, não aparece. */
export function AvisoLiberacoes() {
  const { pode } = useAcesso()
  const { pathname } = useLocation()
  const [avisos, setAvisos] = useState<AvisosLiberacao | null>(null)
  const [aberto, setAberto] = useState(false)
  /** As respostas que já viraram aviso nesta sessão. */
  const avisadas = useRef(new Set<number>())

  const consultar = useCallback(async () => {
    try {
      const novos = await consultarAvisosLiberacao()
      setAvisos(novos)
      for (const minha of novos.minhas) {
        if (minha.situacao === 'PENDENTE' || avisadas.current.has(minha.id)) continue
        avisadas.current.add(minha.id)
        if (minha.situacao === 'APROVADA') {
          const titulo =
            minha.tipo === 'APROVACAO_CONTA' ? 'Conta aprovada: já pode ser paga.' : 'Pedido aprovado: repita a ação.'
          toast.success(titulo, { description: minha.descricao, duration: 15_000 })
        } else {
          toast.error(`Pedido negado: ${minha.resposta ?? ''}`, { description: minha.descricao, duration: 15_000 })
        }
      }
    } catch {
      // Sem servidor, fica como está.
    }
  }, [])

  useEffect(() => {
    const agora = setTimeout(() => void consultar(), 0)
    const relogio = setInterval(() => void consultar(), INTERVALO_MS)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
    }
  }, [consultar, pathname])

  if (!avisos) return null
  const total = avisos.pendentes + avisos.alertas + avisos.minhas.length
  if (total === 0) return null
  const rotulo = `Liberações: ${total} ${total === 1 ? 'aviso' : 'avisos'}`

  return (
    <div
      className="relative"
      onKeyDown={(evento) => evento.key === 'Escape' && setAberto(false)}
      onBlur={(evento) => {
        if (!evento.currentTarget.contains(evento.relatedTarget)) setAberto(false)
      }}
    >
      <button
        type="button"
        title={rotulo}
        aria-label={rotulo}
        aria-expanded={aberto}
        onClick={() => setAberto(!aberto)}
        className="relative rounded-md p-2 hover:bg-realce"
      >
        <ShieldAlert aria-hidden className="size-5" />
        <span
          aria-hidden
          className="absolute top-0 right-0 min-w-4 rounded-full bg-perigo px-1 text-center text-xs font-bold text-white"
        >
          {total}
        </span>
      </button>
      {aberto && (
        <div className="absolute right-0 z-20 mt-2 w-80 rounded-md border border-borda bg-superficie p-2 text-sm shadow-xl">
          {avisos.pendentes > 0 && <p className="p-2 font-medium">{avisos.pendentes} pedido(s) esperando resposta.</p>}
          {avisos.alertas > 0 && <p className="p-2">{avisos.alertas} alerta(s) de hoje.</p>}
          <ul className="max-h-72 overflow-y-auto">
            {avisos.minhas.map((minha) => (
              <li key={minha.id} className="p-2">
                <span className="font-medium">
                  {{ PENDENTE: 'Esperando', APROVADA: 'Aprovado', NEGADA: 'Negado', USADA: 'Usado' }[minha.situacao]}:{' '}
                </span>
                <span className="text-texto-suave">{minha.descricao}</span>
              </li>
            ))}
          </ul>
          {pode('/liberacoes') && (
            <Link
              to="/liberacoes"
              onClick={() => setAberto(false)}
              className="block rounded-md border-t border-borda p-2 font-medium hover:bg-realce"
            >
              Abrir a central
            </Link>
          )}
        </div>
      )}
    </div>
  )
}

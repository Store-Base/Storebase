import { Bell } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { listarLembretes } from '../../services/agenda'
import type { Tarefa } from '../../types/agenda'
import { quando } from '../../utils/agenda'

const INTERVALO_MS = 60_000
/** Avisada quando a agenda muda, para o sino não esperar o próximo minuto. */
export const AGENDA_MUDOU = 'storebase:agenda'

/** Sino com as tarefas cujo aviso já chegou. Só para quem tem a Agenda. */
export function Lembretes() {
  const { pode } = useAcesso()
  return pode('/agenda') ? <Sino /> : null
}

function Sino() {
  const { pathname } = useLocation()
  const [tarefas, setTarefas] = useState<Tarefa[]>([])
  const [aberto, setAberto] = useState(false)
  /** As que já viraram aviso nesta sessão. */
  const avisadas = useRef(new Set<string>())

  const consultar = useCallback(async () => {
    try {
      const lista = await listarLembretes()
      setTarefas(lista)
      for (const tarefa of lista) {
        const chave = `${tarefa.id} ${tarefa.data} ${tarefa.hora}`
        if (avisadas.current.has(chave)) continue
        avisadas.current.add(chave)
        toast.info(`Lembrete: ${tarefa.titulo}`, { id: chave, description: quando(tarefa), duration: 10_000 })
      }
    } catch {
      // Sem servidor, o sino fica como está.
    }
  }, [])

  useEffect(() => {
    const agora = setTimeout(() => void consultar(), 0)
    const relogio = setInterval(() => void consultar(), INTERVALO_MS)
    window.addEventListener(AGENDA_MUDOU, consultar)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
      window.removeEventListener(AGENDA_MUDOU, consultar)
    }
  }, [consultar, pathname])

  const rotulo = tarefas.length ? `Lembretes: ${tarefas.length}` : 'Lembretes: nenhum'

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
        <Bell aria-hidden className="size-5" />
        {tarefas.length > 0 && (
          <span
            aria-hidden
            className="absolute top-0 right-0 min-w-4 rounded-full bg-perigo px-1 text-center text-xs font-bold text-white"
          >
            {tarefas.length}
          </span>
        )}
      </button>
      {aberto && (
        <div className="absolute right-0 z-20 mt-2 w-72 rounded-md border border-borda bg-superficie p-2 text-sm shadow-xl">
          {tarefas.length === 0 ? (
            <p className="p-2 text-texto-suave">Nenhum lembrete agora.</p>
          ) : (
            <ul className="max-h-80 overflow-y-auto">
              {tarefas.map((tarefa) => (
                <li key={tarefa.id}>
                  <Link
                    to="/agenda"
                    onClick={() => setAberto(false)}
                    className="block rounded-md p-2 hover:bg-realce"
                  >
                    <span className="block font-medium">{tarefa.titulo}</span>
                    <span className="text-texto-suave">{quando(tarefa)}</span>
                  </Link>
                </li>
              ))}
            </ul>
          )}
          <Link
            to="/agenda"
            onClick={() => setAberto(false)}
            className="block rounded-md border-t border-borda p-2 font-medium hover:bg-realce"
          >
            Abrir a agenda
          </Link>
        </div>
      )}
    </div>
  )
}

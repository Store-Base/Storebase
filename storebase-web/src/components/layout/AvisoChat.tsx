import { MessageSquare } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { buscarNaoLidas } from '../../services/chat'
import { CHAT_MUDOU } from '../../utils/chat'

const INTERVALO_MS = 15_000

/** Aviso no alto das mensagens que ainda não foram lidas. Só para quem tem o Chat. */
export function AvisoChat({ semLink = false }: { semLink?: boolean }) {
  const { pode } = useAcesso()
  return pode('/chat') ? <Aviso semLink={semLink} /> : null
}

function Aviso({ semLink }: { semLink: boolean }) {
  const { pathname } = useLocation()
  const [total, setTotal] = useState(0)
  /** A última mensagem que já virou aviso nesta sessão. */
  const avisada = useRef(0)

  const consultar = useCallback(async () => {
    try {
      const naoLidas = await buscarNaoLidas()
      setTotal(naoLidas.total)
      if (naoLidas.ultimaId > avisada.current) {
        avisada.current = naoLidas.ultimaId
        // Na própria tela do chat a mensagem já aparece. O texto não vai no aviso.
        if (pathname !== '/chat') {
          toast.info(`Mensagem nova de ${naoLidas.de}`, { id: 'chat', duration: 10_000 })
        }
      }
    } catch {
      // Sem servidor, o aviso fica como está.
    }
  }, [pathname])

  useEffect(() => {
    const agora = setTimeout(() => void consultar(), 0)
    const relogio = setInterval(() => void consultar(), INTERVALO_MS)
    window.addEventListener(CHAT_MUDOU, consultar)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
      window.removeEventListener(CHAT_MUDOU, consultar)
    }
  }, [consultar])

  const novas = `${total} ${total === 1 ? 'mensagem nova' : 'mensagens novas'}`
  const rotulo = total ? `Chat: ${novas}` : 'Chat'
  const classe = `flex items-center gap-2 rounded-md p-2 ${
    total ? 'bg-aviso-fundo px-3 text-sm font-semibold text-aviso-texto' : 'hover:bg-realce'
  }`
  const conteudo = (
    <>
      <MessageSquare aria-hidden className="size-5" />
      {total > 0 && <span>{novas}</span>}
    </>
  )

  // No PDV não há atalho para sair: trocar de tela perderia a venda.
  if (semLink) {
    return total ? (
      <p role="status" className={classe}>
        {conteudo}
      </p>
    ) : null
  }
  return (
    <Link to="/chat" title={rotulo} aria-label={rotulo} className={classe}>
      {conteudo}
    </Link>
  )
}

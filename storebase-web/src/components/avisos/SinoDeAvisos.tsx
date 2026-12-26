import { Megaphone } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { AVISOS_MUDARAM, contarAvisos } from '../../services/avisos'

const INTERVALO_MS = 120_000

/** Quantos avisos sem ler, com o caminho para a central. Só para quem tem a tela. */
export function SinoDeAvisos() {
  const { pode } = useAcesso()
  return pode('/avisos') ? <Contador /> : null
}

function Contador() {
  const { pathname } = useLocation()
  const [quantos, setQuantos] = useState(0)

  const contar = useCallback(() => {
    // Sem servidor, o número fica como está.
    contarAvisos().then(setQuantos, () => {})
  }, [])

  useEffect(() => {
    contar()
    const relogio = setInterval(contar, INTERVALO_MS)
    window.addEventListener(AVISOS_MUDARAM, contar)
    return () => {
      clearInterval(relogio)
      window.removeEventListener(AVISOS_MUDARAM, contar)
    }
  }, [contar, pathname])

  const rotulo = quantos ? `Central de avisos: ${quantos} sem ler` : 'Central de avisos'

  return (
    <Link to="/avisos" title={rotulo} aria-label={rotulo} className="relative rounded-md p-2 hover:bg-realce">
      <Megaphone aria-hidden className="size-5" />
      {quantos > 0 && (
        <span
          aria-hidden
          className="absolute top-0 right-0 min-w-4 rounded-full bg-perigo px-1 text-center text-xs font-bold text-white"
        >
          {quantos > 99 ? '99+' : quantos}
        </span>
      )}
    </Link>
  )
}

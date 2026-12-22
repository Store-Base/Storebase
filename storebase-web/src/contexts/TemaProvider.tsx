import { type ReactNode, useLayoutEffect, useState, useSyncExternalStore } from 'react'
import { gravarTema, lerTema, type Tema } from '../utils/tema'
import { TemaContext } from './TemaContext'

const sistemaEscuro = window.matchMedia('(prefers-color-scheme: dark)')

function observarSistema(aoMudar: () => void) {
  sistemaEscuro.addEventListener('change', aoMudar)
  return () => sistemaEscuro.removeEventListener('change', aoMudar)
}

export function TemaProvider({ children }: { children: ReactNode }) {
  const [tema, setTema] = useState(lerTema)
  const escuroNoSistema = useSyncExternalStore(observarSistema, () => sistemaEscuro.matches)
  const escuro = tema === 'escuro' || (tema === 'sistema' && escuroNoSistema)

  useLayoutEffect(() => {
    document.documentElement.classList.toggle('dark', escuro)
  }, [escuro])

  function mudarTema(novo: Tema) {
    gravarTema(novo)
    setTema(novo)
  }

  return <TemaContext value={{ tema, escuro, mudarTema }}>{children}</TemaContext>
}

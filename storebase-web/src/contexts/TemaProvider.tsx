import { type ReactNode, useLayoutEffect, useState, useSyncExternalStore } from 'react'
import { gravarIdioma, type Idioma, lerIdioma } from '../utils/idioma'
import { gravarLeitura, type Leitura, lerLeitura } from '../utils/leitura'
import type { NomePaleta } from '../utils/paletas'
import {
  gravarCalculadora,
  gravarPaleta,
  gravarTema,
  lerCalculadora,
  lerPaleta,
  lerTema,
  type Tema,
} from '../utils/tema'
import { TemaContext } from './TemaContext'

const sistemaEscuro = window.matchMedia('(prefers-color-scheme: dark)')

function observarSistema(aoMudar: () => void) {
  sistemaEscuro.addEventListener('change', aoMudar)
  return () => sistemaEscuro.removeEventListener('change', aoMudar)
}

export function TemaProvider({ children }: { children: ReactNode }) {
  const [tema, setTema] = useState(lerTema)
  const [leitura, setLeitura] = useState(lerLeitura)
  const [paleta, setPaleta] = useState(lerPaleta)
  const [calculadora, setCalculadora] = useState(lerCalculadora)
  const [idioma, setIdioma] = useState<Idioma>(lerIdioma)
  const escuroNoSistema = useSyncExternalStore(observarSistema, () => sistemaEscuro.matches)
  const escuro = tema === 'escuro' || (tema === 'sistema' && escuroNoSistema)

  useLayoutEffect(() => {
    document.documentElement.classList.toggle('dark', escuro)
  }, [escuro])

  useLayoutEffect(() => {
    document.documentElement.lang = idioma
  }, [idioma])

  function mudarTema(novo: Tema) {
    gravarTema(novo)
    setTema(novo)
  }

  function mudarLeitura(nova: Leitura) {
    gravarLeitura(nova)
    setLeitura(nova)
  }

  function mudarPaleta(nova: NomePaleta | null) {
    gravarPaleta(nova)
    setPaleta(nova)
  }

  function mudarCalculadora(mostrar: boolean) {
    gravarCalculadora(mostrar)
    setCalculadora(mostrar)
  }

  function mudarIdioma(novo: Idioma) {
    gravarIdioma(novo)
    setIdioma(novo)
  }

  return (
    <TemaContext
      value={{
        tema,
        escuro,
        mudarTema,
        leitura,
        mudarLeitura,
        paleta,
        mudarPaleta,
        calculadora,
        mudarCalculadora,
        idioma,
        mudarIdioma,
      }}
    >
      {children}
    </TemaContext>
  )
}

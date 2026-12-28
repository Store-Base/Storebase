import { type ReactNode, useEffect, useState } from 'react'
import { useAcessosTemporarios } from '../hooks/useAcessosTemporarios'
import { definirAoExpirarSessao } from '../services/http'
import type { Sessao } from '../types'
import { apagarSessao, CHAVE_SESSAO, gravarSessao, lerSessao } from '../utils/sessao'
import { AuthContext } from './AuthContext'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState(lerSessao)

  useEffect(() => {
    definirAoExpirarSessao(() => setSessao(null))

    // Entrar ou sair em outra aba vale para esta também. Chave nula é localStorage.clear().
    function aoMudarEmOutraAba(evento: StorageEvent) {
      if (evento.key === CHAVE_SESSAO || evento.key === null) setSessao(lerSessao())
    }
    window.addEventListener('storage', aoMudarEmOutraAba)
    return () => window.removeEventListener('storage', aoMudarEmOutraAba)
  }, [])

  function entrar(nova: Sessao) {
    gravarSessao(nova)
    setSessao(nova)
  }

  function sair() {
    apagarSessao()
    setSessao(null)
  }

  const comEmprestadas = useAcessosTemporarios(sessao)

  return <AuthContext value={{ sessao: comEmprestadas, entrar, sair }}>{children}</AuthContext>
}

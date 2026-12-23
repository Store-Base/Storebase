import { Navigate, Outlet } from 'react-router-dom'
import { SenhaObrigatoria } from '../pages/SenhaObrigatoria'
import { useAuth } from '../hooks/useAuth'

/** Só deixa passar quem entrou no sistema. */
export function RotaProtegida() {
  const { sessao } = useAuth()
  if (!sessao) return <Navigate to="/login" replace />
  return sessao.trocarSenha ? <SenhaObrigatoria /> : <Outlet />
}

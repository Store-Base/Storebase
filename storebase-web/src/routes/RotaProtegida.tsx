import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'

/** Só deixa passar quem entrou no sistema. */
export function RotaProtegida() {
  const { sessao } = useAuth()
  return sessao ? <Outlet /> : <Navigate to="/login" replace />
}

import { Lock } from 'lucide-react'
import type { ReactNode } from 'react'
import { Vazio } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import type { Cargo } from '../types'

export function RotaPorPerfil({ perfis, children }: { perfis: Cargo[]; children: ReactNode }) {
  const { sessao } = useAuth()
  if (sessao && perfis.includes(sessao.cargo)) return children
  return (
    <Vazio
      icone={Lock}
      titulo="Seu perfil não tem acesso a esta tela"
      descricao="Escolha outra opção no menu ou fale com o administrador."
    />
  )
}

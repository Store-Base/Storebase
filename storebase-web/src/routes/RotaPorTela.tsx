import { Lock } from 'lucide-react'
import type { ReactNode } from 'react'
import { Carregando, Vazio } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import type { Tela } from './telas'

export function RotaPorTela({ tela, children }: { tela: Tela; children: ReactNode }) {
  const { pode, carregandoRegime } = useAcesso()
  if (pode(tela.caminho)) return children
  if (tela.regimeCaixa && carregandoRegime) return <Carregando />
  return (
    <Vazio
      icone={Lock}
      titulo="Você não tem acesso a esta tela"
      descricao={
        tela.regimeCaixa
          ? 'O administrador liga o regime de caixa em Configurações e libera a tela em Funcionários.'
          : 'Escolha outra opção no menu ou peça ao administrador para liberar.'
      }
    />
  )
}

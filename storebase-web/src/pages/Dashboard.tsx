import type { ComponentType } from 'react'
import { useNavigate } from 'react-router-dom'
import { DashboardAdministrador } from '../components/dashboard/DashboardAdministrador'
import { DashboardEstoque } from '../components/dashboard/DashboardEstoque'
import { DashboardVendedor } from '../components/dashboard/DashboardVendedor'
import { Botao, Cartao } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { TELAS } from '../routes/telas'
import type { Cargo } from '../types'

const PAINEIS: Record<Cargo, { titulo: string; Painel: ComponentType }> = {
  ADMINISTRADOR: { titulo: 'Painel administrativo', Painel: DashboardAdministrador },
  VENDEDOR: { titulo: 'Painel de vendas', Painel: DashboardVendedor },
  GERENTE_ESTOQUE: { titulo: 'Painel do estoque', Painel: DashboardEstoque },
}

const ATALHOS = [
  '/vendas/nova',
  '/orcamentos',
  '/clientes',
  '/estoque',
  '/produtos',
  '/relatorios/vendas',
]

export default function Dashboard() {
  const navegar = useNavigate()
  const { sessao } = useAuth()
  if (!sessao) return null

  const { titulo, Painel } = PAINEIS[sessao.cargo]
  const atalhos = ATALHOS.flatMap((caminho) =>
    TELAS.filter((tela) => tela.caminho === caminho && tela.perfis.includes(sessao.cargo)),
  )

  return (
    <div className="flex flex-col gap-4">
      <div>
        <p className="text-sm text-texto-suave">Olá, {sessao.nome}</p>
        <h2 className="text-xl font-bold">{titulo}</h2>
      </div>
      <Painel />
      <Cartao titulo="Ações rápidas">
        <div className="flex flex-wrap gap-2">
          {atalhos.map((tela, i) => (
            <Botao
              key={tela.caminho}
              variante={i === 0 ? 'primario' : 'secundario'}
              onClick={() => navegar(tela.caminho)}
            >
              {tela.titulo}
            </Botao>
          ))}
        </div>
      </Cartao>
    </div>
  )
}

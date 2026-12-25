import type { ComponentType } from 'react'
import { useNavigate } from 'react-router-dom'
import { AvisosDoSistema } from '../components/dashboard/AvisosDoSistema'
import { CartaoAlertas } from '../components/dashboard/CartaoAlertas'
import { CartaoEquilibrio } from '../components/dashboard/CartaoEquilibrio'
import { CartaoMeta } from '../components/dashboard/CartaoMeta'
import { CartaoSaldos } from '../components/dashboard/CartaoSaldos'
import { DashboardAdministrador } from '../components/dashboard/DashboardAdministrador'
import { DashboardEstoque } from '../components/dashboard/DashboardEstoque'
import { DashboardVendedor } from '../components/dashboard/DashboardVendedor'
import { Botao, Cartao } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useAuth } from '../hooks/useAuth'
import type { Cargo } from '../types'

const PAINEIS: Record<Cargo, { titulo: string; Painel: ComponentType }> = {
  ADMINISTRADOR: { titulo: 'Painel administrativo', Painel: DashboardAdministrador },
  VENDEDOR: { titulo: 'Painel de vendas', Painel: DashboardVendedor },
  GERENTE_ESTOQUE: { titulo: 'Painel do estoque', Painel: DashboardEstoque },
}

const ATALHOS = [
  '/pdv',
  '/vendas/nova',
  '/orcamentos',
  '/caixa',
  '/clientes',
  '/estoque',
  '/produtos',
  '/relatorios/vendas',
]

export default function Dashboard() {
  const navegar = useNavigate()
  const { sessao } = useAuth()
  const { telas } = useAcesso()
  if (!sessao) return null

  const { titulo, Painel } = PAINEIS[sessao.cargo]
  const atalhos = ATALHOS.flatMap((caminho) =>
    telas.filter((tela) => tela.caminho === caminho),
  )

  return (
    <div className="flex flex-col gap-4">
      <div>
        <p className="text-sm text-texto-suave">Olá, {sessao.nome}</p>
        <h2 className="text-xl font-bold">{titulo}</h2>
      </div>
      {/* O administrador vê também a da loja, no painel dele. */}
      <AvisosDoSistema />
      <CartaoAlertas />
      <CartaoMeta />
      <CartaoSaldos />
      <CartaoEquilibrio />
      <Painel />
      {atalhos.length > 0 && (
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
      )}
    </div>
  )
}

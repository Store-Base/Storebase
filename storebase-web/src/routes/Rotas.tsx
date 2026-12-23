import { type ComponentType, lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from '../components/layout/Layout'
import { Carregando } from '../components/ui'
import { Categorias } from '../pages/Categorias'
import { Clientes } from '../pages/Clientes'
import { Configuracoes } from '../pages/Configuracoes'
import { Devolucoes } from '../pages/Devolucoes'
import { Entradas } from '../pages/Entradas'
import { Estoque } from '../pages/Estoque'
import { Funcionarios } from '../pages/Funcionarios'
import { Login } from '../pages/Login'
import { MatrizTributaria } from '../pages/MatrizTributaria'
import { NaoEncontrada } from '../pages/NaoEncontrada'
import { NovaVenda } from '../pages/NovaVenda'
import { Orcamentos } from '../pages/Orcamentos'
import { Produtos } from '../pages/Produtos'
import { Vendas } from '../pages/Vendas'
import { RotaPorPerfil } from './RotaPorPerfil'
import { RotaProtegida } from './RotaProtegida'
import { TELAS } from './telas'

// Fora do desenvolvimento a página de exemplo nem entra no pacote.
const Componentes = import.meta.env.DEV ? lazy(() => import('../pages/Componentes')) : null

// Em pacotes à parte, por causa da biblioteca de gráficos.
const Dashboard = lazy(() => import('../pages/Dashboard'))
const Relatorios = lazy(() => import('../pages/Relatorios'))

/** Uma página para cada caminho de TELAS. */
const PAGINAS: Record<string, ComponentType> = {
  '/dashboard': Dashboard,
  '/produtos': Produtos,
  '/categorias': Categorias,
  '/clientes': Clientes,
  '/funcionarios': Funcionarios,
  '/orcamentos': Orcamentos,
  '/vendas': Vendas,
  '/vendas/nova': NovaVenda,
  '/devolucoes': Devolucoes,
  '/estoque': Estoque,
  '/entradas': Entradas,
  // A mesma página em todos: o período escolhido continua ao trocar de relatório.
  '/relatorios/vendas': Relatorios,
  '/relatorios/faturamento': Relatorios,
  '/relatorios/clientes': Relatorios,
  '/relatorios/estoque': Relatorios,
  '/relatorios/produtos': Relatorios,
  '/relatorios/mais-vendidos': Relatorios,
  '/relatorios/curva-abc': Relatorios,
  '/matriz-tributaria': MatrizTributaria,
  '/configuracoes': Configuracoes,
}

export function Rotas() {
  return (
    <Suspense>
      <Routes>
        <Route path="/login" element={<Login />} />
        {Componentes && <Route path="/componentes" element={<Componentes />} />}
        <Route element={<RotaProtegida />}>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route path="/relatorios" element={<Navigate to="/relatorios/vendas" replace />} />
          <Route element={<Layout />}>
            {TELAS.map(({ caminho, perfis }) => {
              const Pagina = PAGINAS[caminho]
              return (
                <Route
                  key={caminho}
                  path={caminho}
                  element={
                    <RotaPorPerfil perfis={perfis}>
                      <Suspense fallback={<Carregando />}>
                        <Pagina />
                      </Suspense>
                    </RotaPorPerfil>
                  }
                />
              )
            })}
            <Route path="*" element={<NaoEncontrada />} />
          </Route>
        </Route>
      </Routes>
    </Suspense>
  )
}

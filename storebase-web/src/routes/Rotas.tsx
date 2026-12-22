import { type ComponentType, lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from '../components/layout/Layout'
import { Clientes } from '../pages/Clientes'
import { EmConstrucao } from '../pages/EmConstrucao'
import { Estoque } from '../pages/Estoque'
import { Funcionarios } from '../pages/Funcionarios'
import { Login } from '../pages/Login'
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

/** Telas já migradas. As outras de TELAS mostram "em construção". */
const PAGINAS: Record<string, ComponentType> = {
  '/produtos': Produtos,
  '/clientes': Clientes,
  '/funcionarios': Funcionarios,
  '/orcamentos': Orcamentos,
  '/vendas': Vendas,
  '/vendas/nova': NovaVenda,
  '/estoque': Estoque,
}

export function Rotas() {
  return (
    <Suspense>
      <Routes>
        <Route path="/login" element={<Login />} />
        {Componentes && <Route path="/componentes" element={<Componentes />} />}
        <Route element={<RotaProtegida />}>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route element={<Layout />}>
            {TELAS.map(({ caminho, titulo, perfis }) => {
              const Pagina = PAGINAS[caminho]
              return (
                <Route
                  key={caminho}
                  path={caminho}
                  element={
                    <RotaPorPerfil perfis={perfis}>
                      {Pagina ? <Pagina /> : <EmConstrucao titulo={titulo} />}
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

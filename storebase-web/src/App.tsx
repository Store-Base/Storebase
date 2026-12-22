import { lazy, Suspense } from 'react'
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { Avisos } from './components/ui'
import { TemaProvider } from './contexts/TemaProvider'

// Fora do desenvolvimento a página de exemplo nem entra no pacote.
const Componentes = import.meta.env.DEV ? lazy(() => import('./pages/Componentes')) : null

function Inicio() {
  return (
    <div className="flex min-h-screen items-center justify-center text-center">
      <div>
        <h1 className="text-4xl font-bold">StoreBase</h1>
        <p className="mt-2 text-texto-suave">Sistema de Gerenciamento de Loja</p>
      </div>
    </div>
  )
}

function App() {
  return (
    <TemaProvider>
      <BrowserRouter>
        <Suspense>
          <Routes>
            {Componentes && <Route path="/componentes" element={<Componentes />} />}
            <Route path="*" element={<Inicio />} />
          </Routes>
        </Suspense>
        <Avisos />
      </BrowserRouter>
    </TemaProvider>
  )
}

export default App

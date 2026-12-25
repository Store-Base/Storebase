import { BrowserRouter } from 'react-router-dom'
import { PedidoLiberacao } from './components/autorizacao/PedidoLiberacao'
import { Avisos } from './components/ui'
import { AuthProvider } from './contexts/AuthProvider'
import { TemaProvider } from './contexts/TemaProvider'
import { Rotas } from './routes/Rotas'

function App() {
  return (
    <TemaProvider>
      <AuthProvider>
        <BrowserRouter>
          <Rotas />
        </BrowserRouter>
        <PedidoLiberacao />
      </AuthProvider>
      <Avisos />
    </TemaProvider>
  )
}

export default App

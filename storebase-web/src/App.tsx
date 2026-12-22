import { BrowserRouter } from 'react-router-dom'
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
      </AuthProvider>
      <Avisos />
    </TemaProvider>
  )
}

export default App

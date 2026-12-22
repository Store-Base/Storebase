import { SearchX } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Vazio } from '../components/ui'

export function NaoEncontrada() {
  return (
    <Vazio
      icone={SearchX}
      titulo="Este endereço não existe"
      acao={
        <Link to="/dashboard" className="text-destaque underline">
          Ir para o Dashboard
        </Link>
      }
    />
  )
}

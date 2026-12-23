import { Navigate } from 'react-router-dom'
import { Carregando } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'

/** /relatorios abre o primeiro relatório que a pessoa pode ver. */
export function PrimeiroRelatorio() {
  const { telas, carregandoRegime } = useAcesso()
  const primeiro = telas.find(({ caminho }) => caminho.startsWith('/relatorios/'))
  if (!primeiro && carregandoRegime) return <Carregando />
  return <Navigate to={primeiro?.caminho ?? '/dashboard'} replace />
}

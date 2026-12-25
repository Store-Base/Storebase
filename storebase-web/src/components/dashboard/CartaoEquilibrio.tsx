import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarEquilibrio } from '../../services/cobranca'
import { mesAtual } from '../../utils/plano'
import { NumerosDoEquilibrio } from '../plano/PontoEquilibrio'
import { Cartao } from '../ui'

const doMesAtual = () => buscarEquilibrio(mesAtual())

/** O ponto de equilíbrio do mês, para quem tem a tela do DRE. */
export function CartaoEquilibrio() {
  const { pode } = useAcesso()
  return pode('/dre') ? <Equilibrio /> : null
}

function Equilibrio() {
  const { dados } = useConsulta(doMesAtual)
  if (!dados) return null
  return (
    <Cartao
      titulo="Ponto de equilíbrio do mês"
      acoes={
        <Link className="text-sm font-medium underline" to="/dre">
          Abrir o DRE
        </Link>
      }
    >
      <NumerosDoEquilibrio dados={dados} />
    </Cartao>
  )
}

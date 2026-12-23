import { CircleAlert, TriangleAlert } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../hooks/useConsulta'
import { listarAlertas } from '../../services/atendimento'
import { formatarMoeda } from '../../utils/formatadores'
import { Cartao } from '../ui'

/** O que pede atenção hoje. Sem nada, o cartão não aparece. */
export function CartaoAlertas() {
  const { dados } = useConsulta(listarAlertas)
  if (!dados?.length) return null

  return (
    <Cartao titulo="Alertas">
      <ul className="grid gap-2 sm:grid-cols-2">
        {[...dados]
          .sort((a, b) => Number(b.urgente) - Number(a.urgente))
          .map(({ codigo, urgente, titulo, valor, caminho }) => {
            const Icone = urgente ? CircleAlert : TriangleAlert
            return (
              <li key={codigo}>
                <Link
                  to={caminho}
                  className={`flex min-h-12 items-center gap-3 rounded-md px-3 py-2 text-sm font-medium hover:underline ${
                    urgente ? 'bg-erro-fundo text-erro-texto' : 'bg-aviso-fundo text-aviso-texto'
                  }`}
                >
                  <Icone aria-hidden className="size-5 shrink-0" />
                  <span>
                    {titulo}
                    {valor !== null && `, ${formatarMoeda(valor)}`}
                  </span>
                </Link>
              </li>
            )
          })}
      </ul>
    </Cartao>
  )
}

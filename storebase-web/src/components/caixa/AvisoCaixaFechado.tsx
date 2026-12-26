import { TriangleAlert } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'

/** Vender com o caixa fechado é permitido, mas o valor não entra em caixa nenhum. */
export function AvisoCaixaFechado() {
  const { pode } = useAcesso()
  return (
    <p className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
      <TriangleAlert aria-hidden className="size-5 shrink-0" />
      <span>
        <strong>O caixa está fechado.</strong> Este pedido de venda não vai aparecer em nenhum caixa.{' '}
        {pode('/caixa') ? (
          <Link to="/caixa" className="font-medium underline">
            Abrir o caixa
          </Link>
        ) : (
          'Peça a quem cuida do caixa para abrir.'
        )}
      </span>
    </p>
  )
}

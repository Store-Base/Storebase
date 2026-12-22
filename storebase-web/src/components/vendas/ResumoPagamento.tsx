import { formatarMoeda } from '../../utils/formatadores'
import { linhasDoPagamento } from '../../utils/pagamento'

interface ResumoPagamentoProps {
  subtotal: number
  desconto: number
  porItem: boolean
  juros: number
  total: number
  parcelas: number
  valorParcela: number
  taxaJuros: number
}

export function ResumoPagamento({
  subtotal,
  desconto,
  porItem,
  juros,
  total,
  parcelas,
  valorParcela,
  taxaJuros,
}: ResumoPagamentoProps) {
  const linhas = linhasDoPagamento({ subtotal, desconto, porItem, juros, taxaJuros })

  return (
    <dl className="ml-auto max-w-sm text-sm tabular-nums">
      {linhas.map(({ nome, valor }) => (
        <div key={nome} className="flex justify-between gap-4 py-0.5 text-texto-suave">
          <dt>{nome}</dt>
          <dd>{valor}</dd>
        </div>
      ))}
      <div className="flex justify-between gap-4 pt-1 text-lg font-bold text-destaque">
        <dt>Total</dt>
        <dd>{formatarMoeda(total)}</dd>
      </div>
      {parcelas > 1 && (
        <div className="flex justify-between gap-4 text-texto-suave">
          <dt>Parcelas</dt>
          <dd>
            {parcelas}x de {formatarMoeda(valorParcela)}
          </dd>
        </div>
      )}
    </dl>
  )
}

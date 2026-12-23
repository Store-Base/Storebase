import { formatarMoeda } from '../../utils/formatadores'
import { linhasDepoisDoTotal, linhasDoPagamento } from '../../utils/pagamento'

interface ResumoPagamentoProps {
  subtotal: number
  desconto: number
  porItem: boolean
  impostos: number
  juros: number
  diferenca?: number
  total: number
  parcelas: number
  valorParcela: number
  taxaJuros: number
  creditoUsado?: number
  valorDevolvido?: number
}

export function ResumoPagamento({
  subtotal,
  desconto,
  porItem,
  impostos,
  juros,
  diferenca,
  total,
  parcelas,
  valorParcela,
  taxaJuros,
  creditoUsado,
  valorDevolvido,
}: ResumoPagamentoProps) {
  const linhas = linhasDoPagamento({
    subtotal,
    desconto,
    porItem,
    impostos,
    juros,
    diferenca,
    taxaJuros,
  })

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
      {linhasDepoisDoTotal({ total, creditoUsado, valorDevolvido }).map(({ nome, valor }) => (
        <div key={nome} className="flex justify-between gap-4 py-0.5 text-texto-suave">
          <dt>{nome}</dt>
          <dd>{valor}</dd>
        </div>
      ))}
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

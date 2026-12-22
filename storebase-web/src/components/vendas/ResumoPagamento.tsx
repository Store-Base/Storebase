import { formatarMoeda } from '../../utils/formatadores'

interface ResumoPagamentoProps {
  subtotal: number
  desconto: number
  juros: number
  total: number
  parcelas: number
  valorParcela: number
  taxaJuros: number
}

export function ResumoPagamento({
  subtotal,
  desconto,
  juros,
  total,
  parcelas,
  valorParcela,
  taxaJuros,
}: ResumoPagamentoProps) {
  const linhas = [
    { nome: 'Subtotal', valor: formatarMoeda(subtotal) },
    ...(desconto > 0 ? [{ nome: 'Desconto', valor: `- ${formatarMoeda(desconto)}` }] : []),
    ...(juros > 0
      ? [{ nome: `Juros (${taxaJuros.toLocaleString('pt-BR')}% por parcela)`, valor: `+ ${formatarMoeda(juros)}` }]
      : []),
  ]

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

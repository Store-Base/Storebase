import { ArcElement, Chart, Tooltip } from 'chart.js'
import { Doughnut } from 'react-chartjs-2'
import { useTema } from '../../hooks/useTema'
import { formatarMoeda } from '../../utils/formatadores'
import { type CorSerie, coresDoGrafico, OPCOES_BASE } from './opcoes'

Chart.register(ArcElement, Tooltip)

const PERCENTUAL = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 1 })

interface GraficoRoscaProps {
  /** Lida pelo leitor de tela no lugar do desenho. */
  descricao: string
  /** Texto pequeno acima do total, no centro. */
  nomeTotal: string
  /** A cor acompanha a parte, e não a posição dela. */
  partes: { nome: string; valor: number; cor: CorSerie }[]
}

/** Partes de um total em reais, com a lista de valores ao lado. */
export function GraficoRosca({ descricao, nomeTotal, partes }: GraficoRoscaProps) {
  const cores = coresDoGrafico(useTema().escuro)
  const total = partes.reduce((soma, { valor }) => soma + valor, 0)
  return (
    <div className="flex flex-wrap items-center gap-6">
      <div className="relative mx-auto size-56 shrink-0">
        <p className="absolute inset-0 flex flex-col items-center justify-center">
          <span className="text-xs text-texto-suave">{nomeTotal}</span>
          <span className="font-bold">{formatarMoeda(total)}</span>
        </p>
        {/* Depois do texto, para a dica do gráfico ficar por cima dele. */}
        <Doughnut
          className="relative"
          aria-label={descricao}
          data={{
            labels: partes.map(({ nome }) => nome),
            datasets: [
              {
                data: partes.map(({ valor }) => valor),
                backgroundColor: partes.map(({ cor }) => cores[cor]),
                borderColor: cores.fundo,
                borderWidth: 2,
              },
            ],
          }}
          options={{
            ...OPCOES_BASE,
            cutout: '68%',
            plugins: {
              // A lista ao lado já é a legenda.
              legend: { display: false },
              tooltip: {
                callbacks: {
                  label: ({ parsed }) =>
                    ` ${formatarMoeda(parsed)} (${PERCENTUAL.format(parsed / total)})`,
                },
              },
            },
          }}
        />
      </div>
      <dl className="min-w-60 flex-1 text-sm tabular-nums">
        {partes.map(({ nome, valor, cor }) => (
          <div key={nome} className="flex items-center gap-2 border-b border-borda py-1.5">
            <span
              aria-hidden
              className="size-3 shrink-0 rounded-sm"
              style={{ backgroundColor: cores[cor] }}
            />
            <dt className="flex-1">{nome}</dt>
            <dd>{formatarMoeda(valor)}</dd>
            <dd className="w-14 text-right text-texto-suave">{PERCENTUAL.format(valor / total)}</dd>
          </div>
        ))}
      </dl>
    </div>
  )
}

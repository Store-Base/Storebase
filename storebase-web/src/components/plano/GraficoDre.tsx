import { BarElement, CategoryScale, Chart, Legend, LinearScale, Tooltip } from 'chart.js'
import { Bar } from 'react-chartjs-2'
import { useTema } from '../../hooks/useTema'
import { formatarMoeda } from '../../utils/formatadores'
import { type CorSerie, coresDoGrafico, moedaCurta, OPCOES_BASE } from '../graficos/opcoes'

Chart.register(BarElement, CategoryScale, Legend, LinearScale, Tooltip)

const CORES: CorSerie[] = ['azul', 'laranja', 'verde', 'amarelo', 'roxo']

/** Os meses lado a lado, uma cor por série. Aceita valores negativos. */
export function GraficoDre({
  rotulos,
  series,
}: {
  rotulos: string[]
  series: { nome: string; valores: number[] }[]
}) {
  const cores = coresDoGrafico(useTema().escuro)
  return (
    <div className="relative h-72">
      <Bar
        aria-label="Comparação dos meses"
        data={{
          labels: rotulos,
          datasets: series.map(({ nome, valores }, i) => ({
            label: nome,
            data: valores,
            backgroundColor: cores[CORES[i % CORES.length]],
          })),
        }}
        options={{
          ...OPCOES_BASE,
          interaction: { mode: 'index', intersect: false },
          plugins: {
            legend: { labels: { color: cores.texto } },
            tooltip: {
              callbacks: {
                label: ({ dataset, parsed }) => ` ${dataset.label}: ${formatarMoeda(parsed.y ?? 0)}`,
              },
            },
          },
          scales: {
            x: { ticks: { color: cores.texto }, grid: { display: false } },
            y: {
              ticks: { color: cores.texto, callback: (valor) => moedaCurta(Number(valor)) },
              grid: { color: cores.grade },
            },
          },
        }}
      />
    </div>
  )
}

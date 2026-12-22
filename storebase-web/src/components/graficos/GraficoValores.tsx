import {
  CategoryScale,
  Chart,
  Filler,
  Legend,
  LinearScale,
  LineElement,
  PointElement,
  Tooltip,
} from 'chart.js'
import { Line } from 'react-chartjs-2'
import { useTema } from '../../hooks/useTema'
import { formatarMoeda } from '../../utils/formatadores'
import { type CorSerie, coresDoGrafico, moedaCurta, OPCOES_BASE } from './opcoes'

Chart.register(CategoryScale, Filler, Legend, LinearScale, LineElement, PointElement, Tooltip)

interface GraficoValoresProps {
  /** Lida pelo leitor de tela no lugar do desenho. */
  descricao: string
  rotulos: string[]
  series: { nome: string; valores: number[]; cor: CorSerie }[]
}

/** Valores em reais ao longo do tempo. */
export function GraficoValores({ descricao, rotulos, series }: GraficoValoresProps) {
  const cores = coresDoGrafico(useTema().escuro)
  return (
    <div className="relative h-72 print:[&_canvas]:w-full!">
      <Line
        aria-label={descricao}
        data={{
          labels: rotulos,
          datasets: series.map(({ nome, valores, cor }) => ({
            label: nome,
            data: valores,
            borderColor: cores[cor],
            backgroundColor: `${cores[cor]}1a`,
            pointBackgroundColor: cores[cor],
            borderWidth: 2,
            pointRadius: 4,
            pointHoverRadius: 6,
            fill: series.length === 1,
          })),
        }}
        options={{
          ...OPCOES_BASE,
          interaction: { mode: 'index', intersect: false },
          plugins: {
            legend: {
              display: series.length > 1,
              labels: { color: cores.texto, usePointStyle: true },
            },
            tooltip: {
              callbacks: {
                label: ({ dataset, parsed }) => ` ${dataset.label}: ${formatarMoeda(parsed.y ?? 0)}`,
              },
            },
          },
          scales: {
            x: { ticks: { color: cores.texto }, grid: { display: false } },
            y: {
              beginAtZero: true,
              ticks: {
                color: cores.texto,
                maxTicksLimit: 6,
                callback: (valor) => moedaCurta(Number(valor)),
              },
              grid: { color: cores.grade },
            },
          },
        }}
      />
    </div>
  )
}

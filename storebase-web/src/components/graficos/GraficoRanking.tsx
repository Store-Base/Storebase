import { BarElement, CategoryScale, Chart, LinearScale, Tooltip } from 'chart.js'
import { Bar } from 'react-chartjs-2'
import { useTema } from '../../hooks/useTema'
import { coresDoGrafico, OPCOES_BASE } from './opcoes'

Chart.register(BarElement, CategoryScale, LinearScale, Tooltip)

const MAXIMO_LETRAS = 26

interface GraficoRankingProps {
  /** Lida pelo leitor de tela no lugar do desenho. */
  descricao: string
  /** O que as barras contam, como "Quantidade vendida". */
  medida: string
  itens: { nome: string; valor: number }[]
}

/** Barras deitadas, para caber o nome do produto. */
export function GraficoRanking({ descricao, medida, itens }: GraficoRankingProps) {
  const cores = coresDoGrafico(useTema().escuro)
  return (
    <div className="relative print:[&_canvas]:w-full!" style={{ height: `${itens.length * 2.25 + 3}rem` }}>
      <Bar
        aria-label={descricao}
        data={{
          labels: itens.map(({ nome }) => nome),
          datasets: [
            {
              label: medida,
              data: itens.map(({ valor }) => valor),
              backgroundColor: cores.azul,
              borderRadius: 4,
              maxBarThickness: 22,
            },
          ],
        }}
        options={{
          ...OPCOES_BASE,
          indexAxis: 'y',
          plugins: { legend: { display: false } },
          scales: {
            x: {
              beginAtZero: true,
              ticks: { color: cores.texto, precision: 0 },
              grid: { color: cores.grade },
            },
            y: {
              ticks: {
                color: cores.texto,
                autoSkip: false,
                callback: (_, indice) => {
                  const nome = itens[indice]?.nome ?? ''
                  return nome.length > MAXIMO_LETRAS ? `${nome.slice(0, MAXIMO_LETRAS)}…` : nome
                },
              },
              grid: { display: false },
            },
          },
        }}
      />
    </div>
  )
}

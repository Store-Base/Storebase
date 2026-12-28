import { BarElement, CategoryScale, Chart as ChartJS, Legend, LinearScale, Tooltip } from 'chart.js'
import { AlertTriangle, Box, CalendarClock, Repeat, TrendingDown, Users } from 'lucide-react'
import { Bar } from 'react-chartjs-2'
import { coresDoGrafico } from '../components/graficos/opcoes'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../components/ui'
import { useTema } from '../hooks/useTema'
import { buscarPainelAssinaturas } from '../services/assinaturas'
import type { RenovacaoProxima, ResumoPlanoPainel } from '../types'
import { formatarData, formatarMoeda } from '../utils/formatadores'

ChartJS.register(CategoryScale, LinearScale, BarElement, Tooltip, Legend)

/** Painel de assinaturas (N305): receita recorrente mensal (MRR), ativas, pausadas, inadimplência, churn e renovações. */
export default function PainelAssinaturas() {
  const { tema } = useTema()
  const escuro = tema === 'escuro'
  const cores = coresDoGrafico(escuro)

  const colunasPlano: Coluna<ResumoPlanoPainel>[] = [
    { titulo: 'Plano', celula: (p) => <span className="font-medium">{p.nome}</span> },
    { titulo: 'Assinaturas ativas', celula: (p) => p.ativas },
    { titulo: 'Receita mensal (MRR)', celula: (p) => formatarMoeda(p.receitaMensal) },
  ]

  const colunasRenovacao: Coluna<RenovacaoProxima>[] = [
    { titulo: 'Data', celula: (r) => formatarData(r.data) },
    { titulo: 'Cliente', celula: (r) => <span className="font-medium">{r.cliente}</span> },
    { titulo: 'Plano', celula: (r) => r.plano },
    { titulo: 'Valor', celula: (r) => formatarMoeda(r.valor) },
  ]

  return (
    <ResultadoConsulta consultar={buscarPainelAssinaturas}>
      {(painel) => (
        <div className="space-y-6">
          <Indicadores
            itens={[
              {
                nome: 'Receita mensal recorrente (MRR)',
                valor: formatarMoeda(painel.receitaMensalRecorrente),
                detalhe: 'Planos maiores convertidos para valor mensal',
                icone: Repeat,
                tom: 'sucesso',
              },
              {
                nome: 'Assinaturas ativas',
                valor: painel.ativas,
                detalhe: `${painel.pausadas} pausada(s)`,
                icone: Users,
              },
              {
                nome: 'Inadimplentes',
                valor: painel.inadimplentes,
                detalhe: `${formatarMoeda(painel.valorVencido)} vencido(s)`,
                icone: AlertTriangle,
                tom: painel.inadimplentes > 0 ? 'erro' : 'neutro',
              },
              {
                nome: 'Canceladas no mês',
                valor: `${painel.canceladasNoMes} (${painel.taxaCancelamentoMes.toFixed(1)}%)`,
                detalhe: 'Taxa de cancelamento do mês atual',
                icone: TrendingDown,
                tom: painel.canceladasNoMes > 0 ? 'aviso' : 'neutro',
              },
              {
                nome: 'Em aberto (total)',
                valor: formatarMoeda(painel.valorEmAberto),
                detalhe: 'Cobranças ainda não quitadas',
                icone: CalendarClock,
              },
              {
                nome: 'Caixas pendentes no mês',
                valor: painel.entregasPendentesMes,
                detalhe: 'Aguardando separação/baixa de estoque',
                icone: Box,
                tom: painel.entregasPendentesMes > 0 ? 'aviso' : 'neutro',
              },
            ]}
          />

          <Cartao titulo="Adesões e cancelamentos (últimos 6 meses)">
            <div className="h-64">
              <Bar
                data={{
                  labels: painel.ultimosMeses.map((m) => m.mes),
                  datasets: [
                    {
                      label: 'Adesões',
                      data: painel.ultimosMeses.map((m) => m.adesoes),
                      backgroundColor: cores.azul,
                      borderRadius: 4,
                    },
                    {
                      label: 'Cancelamentos',
                      data: painel.ultimosMeses.map((m) => m.cancelamentos),
                      backgroundColor: cores.laranja,
                      borderRadius: 4,
                    },
                  ],
                }}
                options={{
                  responsive: true,
                  maintainAspectRatio: false,
                  plugins: { legend: { labels: { color: cores.texto } } },
                  scales: {
                    x: { ticks: { color: cores.texto }, grid: { color: cores.grade } },
                    y: { beginAtZero: true, ticks: { stepSize: 1, color: cores.texto }, grid: { color: cores.grade } },
                  },
                }}
              />
            </div>
          </Cartao>

          <div className="grid gap-6 lg:grid-cols-2">
            <Cartao titulo="Distribuição por plano">
              {painel.porPlano.length === 0 ? (
                <Vazio icone={Repeat} titulo="Sem assinaturas ativas" />
              ) : (
                <Tabela
                  legenda="Assinaturas por plano"
                  colunas={colunasPlano}
                  linhas={painel.porPlano}
                  chave={({ planoId }) => planoId}
                />
              )}
            </Cartao>

            <Cartao titulo="Renovações nos próximos 15 dias">
              {painel.proximasRenovacoes.length === 0 ? (
                <Vazio
                  icone={CalendarClock}
                  titulo="Nenhuma renovação nos próximos 15 dias"
                  descricao="As datas de renovação também aparecem na Agenda."
                />
              ) : (
                <Tabela
                  legenda="Próximas renovações"
                  colunas={colunasRenovacao}
                  linhas={painel.proximasRenovacoes}
                  chave={({ assinaturaId }) => assinaturaId}
                />
              )}
            </Cartao>
          </div>
        </div>
      )}
    </ResultadoConsulta>
  )
}

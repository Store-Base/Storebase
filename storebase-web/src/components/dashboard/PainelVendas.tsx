import { ShoppingCart } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { buscarVendasPeriodo } from '../../services/dashboard'
import type { Periodo, VendaResumo, VendasPeriodo } from '../../types'
import { erroPeriodo, evolucaoDasVendas, ultimosDias } from '../../utils/datas'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { GraficoValores } from '../graficos/GraficoValores'
import {
  Cartao,
  type Coluna,
  DatasPeriodo,
  Indicadores,
  ResultadoConsulta,
  Tabela,
  Vazio,
} from '../ui'

const colunas = (nomeForma: (codigo: string | null) => string): Coluna<VendaResumo>[] => [
  {
    titulo: 'Código',
    celula: (venda) => <span className="tabular-nums">{formatarCodigo(venda.id)}</span>,
  },
  { titulo: 'Cliente', celula: (venda) => venda.clienteNome },
  {
    titulo: 'Pagamento',
    celula: (venda) => nomeForma(venda.formaPagamento),
  },
  { titulo: 'Total', numerica: true, celula: (venda) => formatarMoeda(venda.total) },
]

interface PainelVendasProps {
  tituloPeriodo: string
  tituloVendas: string
  vendas: VendaResumo[]
}

/** Vendas do período escolhido e as últimas, no dashboard do administrador e do vendedor. */
export function PainelVendas({ tituloPeriodo, tituloVendas, vendas }: PainelVendasProps) {
  const { pode } = useAcesso()
  const { nomeForma } = useFormasPagamento()
  const [periodo, setPeriodo] = useState(() => ultimosDias(7))
  const erro = erroPeriodo(periodo)

  return (
    <>
      <Cartao titulo={tituloPeriodo}>
        <div className="flex flex-col gap-4">
          <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
          {erro ? <Vazio titulo={erro} /> : <Resultado titulo={tituloPeriodo} periodo={periodo} />}
        </div>
      </Cartao>
      <Cartao
        titulo={tituloVendas}
        acoes={
          pode('/vendas') && (
            <Link to="/vendas" className="text-sm font-medium text-destaque hover:underline">
              Ver todas
            </Link>
          )
        }
      >
        <Tabela
          legenda={tituloVendas}
          colunas={colunas(nomeForma)}
          linhas={vendas}
          chave={(venda) => venda.id}
          vazio={<Vazio icone={ShoppingCart} titulo="Nenhum pedido de venda registrado" />}
        />
      </Cartao>
    </>
  )
}

function Resultado({ titulo, periodo }: { titulo: string; periodo: Periodo }) {
  const consultar = useCallback(() => buscarVendasPeriodo(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(vendas) => <Valores titulo={titulo} periodo={periodo} vendas={vendas} />}
    </ResultadoConsulta>
  )
}

function Valores({
  titulo,
  periodo,
  vendas,
}: {
  titulo: string
  periodo: Periodo
  vendas: VendasPeriodo
}) {
  const { passo, pontos } = evolucaoDasVendas(vendas.porDia, periodo)
  const [numero, setNumero] = useState<Numero>()
  const explicar = (titulo: string, medida: Numero['medida']) => () =>
    setNumero({ titulo, medida, origem: 'DASHBOARD', periodo })
  const descricao = pontos.map(({ nome, valor }) => `${nome}: ${formatarMoeda(valor)}`).join('; ')
  return (
    <>
      <Indicadores
        itens={[
          {
            nome: 'Faturamento',
            valor: formatarMoeda(vendas.total),
            detalhe: 'com impostos e juros, sem o devolvido',
            aoClicar: explicar('Faturamento do período', 'liquido'),
          },
          {
            nome: 'Vendas',
            valor: vendas.quantidade,
            detalhe: 'sem as canceladas',
            aoClicar: explicar('Vendas do período', 'quantidade'),
          },
          {
            nome: 'Ticket médio',
            valor: formatarMoeda(vendas.ticketMedio),
            detalhe: 'por pedido de venda',
            aoClicar: explicar('Ticket médio do período', 'ticket'),
          },
        ]}
      />
      {vendas.quantidade === 0 ? (
        <Vazio icone={ShoppingCart} titulo="Nenhum pedido de venda no período" />
      ) : (
        <GraficoValores
          descricao={`${titulo}, por ${passo}. ${descricao}`}
          rotulos={pontos.map(({ nome }) => nome)}
          series={[{ nome: 'Vendas', valores: pontos.map(({ valor }) => valor), cor: 'azul' }]}
        />
      )}
      {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
    </>
  )
}

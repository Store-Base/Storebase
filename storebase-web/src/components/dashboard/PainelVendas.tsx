import { ShoppingCart } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import type { PontoGrafico, VendaResumo } from '../../types'
import { completarSemana } from '../../utils/datas'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { GraficoValores } from '../graficos/GraficoValores'
import { Cartao, type Coluna, Tabela, Vazio } from '../ui'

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
  tituloGrafico: string
  grafico: PontoGrafico[]
  tituloVendas: string
  vendas: VendaResumo[]
}

/** Gráfico da semana e últimas vendas, no dashboard do administrador e do vendedor. */
export function PainelVendas({ tituloGrafico, grafico, tituloVendas, vendas }: PainelVendasProps) {
  const { pode } = useAcesso()
  const { nomeForma } = useFormasPagamento()
  const semana = completarSemana(grafico)
  const descricao = semana.map(({ dia, total }) => `${dia}: ${formatarMoeda(total)}`).join('; ')

  return (
    <div className="grid gap-4 xl:grid-cols-2">
      <Cartao titulo={tituloGrafico} className="min-w-0">
        <GraficoValores
          descricao={`${tituloGrafico}. ${descricao}`}
          rotulos={semana.map(({ dia }) => dia)}
          series={[{ nome: 'Vendas', valores: semana.map(({ total }) => total), cor: 'azul' }]}
        />
      </Cartao>
      <Cartao
        titulo={tituloVendas}
        className="min-w-0"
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
          vazio={<Vazio icone={ShoppingCart} titulo="Nenhuma venda registrada" />}
        />
      </Cartao>
    </div>
  )
}

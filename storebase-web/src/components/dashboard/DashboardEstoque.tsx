import { CircleAlert, CircleCheck, DollarSign, Package, TriangleAlert } from 'lucide-react'
import { buscarResumoEstoque } from '../../services/dashboard'
import type { AlertaEstoque } from '../../types'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { EtiquetaSituacao } from '../estoque/EtiquetaSituacao'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../ui'

const COLUNAS: Coluna<AlertaEstoque>[] = [
  {
    titulo: 'Código',
    celula: (item) => <span className="tabular-nums">{formatarCodigo(item.produtoId)}</span>,
  },
  { titulo: 'Produto', celula: (item) => <span className="font-medium">{item.nomeProduto}</span> },
  { titulo: 'Referência', celula: (item) => item.codigo },
  { titulo: 'Quantidade', numerica: true, celula: (item) => item.quantidade },
  { titulo: 'Situação', celula: (item) => <EtiquetaSituacao situacao={item.status} /> },
]

export function DashboardEstoque() {
  return (
    <ResultadoConsulta consultar={buscarResumoEstoque}>
      {(resumo) => (
        <>
          <Indicadores
            itens={[
              {
                nome: 'Total de produtos',
                valor: resumo.totalProdutos,
                detalhe: `${resumo.produtosOK} em nível OK`,
                icone: Package,
              },
              {
                nome: 'Estoque crítico',
                valor: resumo.produtosCriticos,
                detalhe: 'abaixo da metade do mínimo',
                icone: TriangleAlert,
                tom: resumo.produtosCriticos > 0 ? 'erro' : 'neutro',
              },
              {
                nome: 'Estoque baixo',
                valor: resumo.produtosBaixos,
                detalhe: 'abaixo do mínimo',
                icone: CircleAlert,
                tom: resumo.produtosBaixos > 0 ? 'aviso' : 'neutro',
              },
              {
                nome: 'Valor em estoque',
                valor: formatarMoeda(resumo.valorTotalEstoque),
                detalhe: 'custo total',
                icone: DollarSign,
              },
            ]}
          />
          <Cartao titulo="Produtos que precisam de atenção">
            <Tabela
              legenda="Produtos que precisam de atenção"
              colunas={COLUNAS}
              linhas={resumo.alertas}
              chave={(item) => item.produtoId}
              vazio={
                <Vazio icone={CircleCheck} titulo="Todos os produtos estão com estoque adequado" />
              }
            />
          </Cartao>
        </>
      )}
    </ResultadoConsulta>
  )
}

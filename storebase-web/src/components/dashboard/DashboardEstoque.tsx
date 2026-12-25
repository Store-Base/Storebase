import { CircleAlert, CircleCheck, DollarSign, Package, TriangleAlert } from 'lucide-react'
import { useState } from 'react'
import { valorDoEstoque } from '../../services/analises'
import { buscarResumoEstoque } from '../../services/dashboard'
import type { AlertaEstoque } from '../../types'
import type { ItemValorEstoque } from '../../types/analise'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { EtiquetaSituacao } from '../estoque/EtiquetaSituacao'
import {
  Cartao,
  type Coluna,
  Indicadores,
  Modal,
  ResultadoConsulta,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../ui'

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

const COLUNAS_VALOR: Coluna<ItemValorEstoque>[] = [
  { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  { titulo: 'Referência', celula: ({ codigo }) => codigo },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Custo', numerica: true, celula: ({ custo }) => formatarMoeda(custo) },
  { titulo: 'Quantidade vezes custo', numerica: true, celula: ({ total }) => formatarMoeda(total) },
]

function ValorEmEstoque({ aoFechar }: { aoFechar: () => void }) {
  return (
    <Modal aberto titulo="Valor em estoque" aoFechar={aoFechar} largura="grande">
      <ResultadoConsulta consultar={valorDoEstoque}>
        {(itens) => (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-texto-suave">
              Soma de quantidade vezes custo dos produtos ativos, sem os kits:{' '}
              <strong className="text-texto">
                {formatarMoeda(itens.reduce((soma, item) => soma + item.total, 0))}
              </strong>
            </p>
            <TabelaPaginada
              legenda="Produtos que compõem o valor em estoque"
              colunas={COLUNAS_VALOR}
              linhas={itens.map((item, chave) => ({ ...item, chave }))}
              chave={(item) => (item as ItemValorEstoque & { chave: number }).chave}
              vazio={<Vazio titulo="Nada em estoque" />}
            />
          </div>
        )}
      </ResultadoConsulta>
    </Modal>
  )
}

export function DashboardEstoque() {
  const [explicando, setExplicando] = useState(false)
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
                aoClicar: () => setExplicando(true),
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
          {explicando && <ValorEmEstoque aoFechar={() => setExplicando(false)} />}
        </>
      )}
    </ResultadoConsulta>
  )
}

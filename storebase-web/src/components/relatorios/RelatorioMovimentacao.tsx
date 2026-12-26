import { useCallback } from 'react'
import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import { relatorioMovimentacao } from '../../services/relatorios'
import type { MovimentacaoProduto, Periodo } from '../../types'
import { formatarCodigo, textoPeriodo } from '../../utils/formatadores'
import { type Coluna, Indicadores, ResultadoConsulta, TabelaPaginada, Vazio } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

const COMO_LER =
  'O saldo inicial mais as entradas menos as saídas dá o saldo final. O histórico começa no dia em que a loja passou a usar esta versão, com a quantidade que cada produto tinha.'

const colunas = (comKardex: boolean): Coluna<MovimentacaoProduto>[] => [
  {
    titulo: 'Código',
    celula: ({ produtoId }) => <span className="tabular-nums">{formatarCodigo(produtoId)}</span>,
  },
  {
    titulo: 'Produto',
    celula: ({ produtoId, produto }) =>
      comKardex ? (
        <Link
          to={`/relatorios/kardex?produto=${produtoId}`}
          title="Abrir o kardex"
          className="font-medium text-destaque hover:underline"
        >
          {produto}
        </Link>
      ) : (
        <span className="font-medium">{produto}</span>
      ),
  },
  { titulo: 'Referência', celula: ({ codigo }) => codigo },
  { titulo: 'Categoria', celula: ({ categoria }) => categoria },
  { titulo: 'Saldo inicial', numerica: true, celula: ({ saldoInicial }) => saldoInicial },
  { titulo: 'Entradas', numerica: true, celula: ({ entradas }) => entradas },
  { titulo: 'Saídas', numerica: true, celula: ({ saidas }) => saidas },
  {
    titulo: 'Saldo final',
    numerica: true,
    celula: ({ saldoFinal }) => <span className="font-semibold">{saldoFinal}</span>,
  },
]

export function RelatorioMovimentacao({ periodo }: { periodo: Periodo }) {
  const { pode } = useAcesso()
  const consultar = useCallback(() => relatorioMovimentacao(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(produtos) => {
        if (produtos.length === 0) return <Vazio titulo="Nenhum produto no período" />
        const somar = (campo: 'saldoInicial' | 'entradas' | 'saidas' | 'saldoFinal') =>
          formatarQuantidade(produtos.reduce((soma, produto) => soma + produto[campo], 0))
        const indicadores = [
          { nome: 'Saldo inicial', valor: somar('saldoInicial'), detalhe: 'unidades' },
          { nome: 'Entradas', valor: somar('entradas'), detalhe: 'unidades' },
          { nome: 'Saídas', valor: somar('saidas'), detalhe: 'unidades' },
          { nome: 'Saldo final', valor: somar('saldoFinal'), detalhe: 'unidades' },
        ]
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`movimentacao-do-estoque-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Movimentação do estoque',
                  recorte: textoPeriodo(periodo),
                  indicadores,
                  secoes: [
                    {
                      titulo: 'Entradas e saídas por produto',
                      colunas: [
                        { titulo: 'Código', largura: 18 },
                        { titulo: 'Produto' },
                        { titulo: 'Categoria', largura: 32 },
                        { titulo: 'Saldo inicial', numerica: true, largura: 22 },
                        { titulo: 'Entradas', numerica: true, largura: 18 },
                        { titulo: 'Saídas', numerica: true, largura: 16 },
                        { titulo: 'Saldo final', numerica: true, largura: 20 },
                      ],
                      linhas: produtos.map((produto) => [
                        formatarCodigo(produto.produtoId),
                        produto.produto,
                        produto.categoria ?? '',
                        formatarQuantidade(produto.saldoInicial),
                        formatarQuantidade(produto.entradas),
                        formatarQuantidade(produto.saidas),
                        formatarQuantidade(produto.saldoFinal),
                      ]),
                      total: ['Total', '', '', ...indicadores.map(({ valor }) => valor)],
                    },
                  ],
                  observacao: COMO_LER,
                })}
              />
            </div>
            <Indicadores itens={indicadores} />
            <TabelaPaginada
              legenda="Movimentação do estoque por produto"
              colunas={colunas(pode('/relatorios/kardex'))}
              linhas={produtos}
              chave={({ produtoId }) => produtoId}
            />
            <p className="text-sm text-texto-suave">{COMO_LER}</p>
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

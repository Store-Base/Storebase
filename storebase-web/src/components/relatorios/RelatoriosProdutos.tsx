import { useCallback, useState } from 'react'
import {
  relatorioEstoque,
  relatorioMaisVendidos,
  relatorioProdutos,
} from '../../services/relatorios'
import type {
  Periodo,
  ProdutoMaisVendido,
  ProdutoVendidoPeriodo,
  RelatorioEstoqueItem,
  SituacaoEstoque,
} from '../../types'
import { dataIso } from '../../utils/datas'
import { NOME_SITUACAO } from '../../utils/estoque'
import { formatarCodigo, formatarData, formatarMoeda, textoPeriodo } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { EtiquetaSituacao } from '../estoque/EtiquetaSituacao'
import { GraficoRanking } from '../graficos/GraficoRanking'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

const COLUNAS_ESTOQUE: Coluna<RelatorioEstoqueItem>[] = [
  {
    titulo: 'Produto',
    celula: ({ nomeProduto }) => <span className="font-medium">{nomeProduto}</span>,
  },
  { titulo: 'Referência', celula: ({ codigo }) => codigo },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Situação', celula: ({ status }) => <EtiquetaSituacao situacao={status} /> },
]

export function RelatorioEstoqueAtual() {
  return (
    <ResultadoConsulta consultar={relatorioEstoque}>
      {(itens) => {
        const contar = (situacao: SituacaoEstoque) =>
          itens.filter(({ status }) => status === situacao).length
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`relatorio-de-estoque-${dataIso(new Date())}`}
                montar={() => ({
                  titulo: 'Relatório de estoque',
                  recorte: `Posição em ${formatarData(dataIso(new Date()))}`,
                  indicadores: [
                    { nome: 'Estoque OK', valor: String(contar('OK')) },
                    { nome: 'Estoque baixo', valor: String(contar('BAIXO')) },
                    { nome: 'Estoque crítico', valor: String(contar('CRITICO')) },
                  ],
                  secoes: [
                    {
                      titulo: 'Posição do estoque',
                      colunas: [
                        { titulo: 'Referência', largura: 40 },
                        { titulo: 'Produto' },
                        { titulo: 'Quantidade', numerica: true, largura: 28 },
                        { titulo: 'Situação', largura: 28 },
                      ],
                      linhas: itens.map((item) => [
                        item.codigo,
                        item.nomeProduto,
                        formatarQuantidade(item.quantidade),
                        NOME_SITUACAO[item.status],
                      ]),
                      vazio: 'Nenhum produto cadastrado.',
                    },
                  ],
                })}
              />
            </div>
            <Indicadores
              itens={[
                { nome: 'Estoque OK', valor: contar('OK'), tom: 'sucesso' },
                { nome: 'Estoque baixo', valor: contar('BAIXO'), tom: 'aviso' },
                { nome: 'Estoque crítico', valor: contar('CRITICO'), tom: 'erro' },
              ]}
            />
            <Tabela
              legenda="Posição do estoque"
              colunas={COLUNAS_ESTOQUE}
              linhas={itens}
              chave={({ codigo }) => codigo}
            />
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

const SEM_DESCONTO = 'O valor dos itens não considera o desconto, os impostos nem os juros do pedido de venda.'

const VAZIO = <Vazio titulo="Nenhum produto vendido no período" />

const COLUNAS_PRODUTO: Coluna<ProdutoVendidoPeriodo & { posicao: number }>[] = [
  { titulo: 'Produto', celula: ({ produto }) => <span className="font-medium">{produto}</span> },
  {
    titulo: 'Quantidade vendida',
    numerica: true,
    celula: ({ quantidadeVendida }) => quantidadeVendida,
  },
]

export function RelatorioProdutosPeriodo({ periodo }: { periodo: Periodo }) {
  const [numero, setNumero] = useState<Numero>()
  const colunas: Coluna<ProdutoVendidoPeriodo & { posicao: number }>[] = COLUNAS_PRODUTO.map((coluna) =>
    coluna.titulo === 'Quantidade vendida'
      ? {
          ...coluna,
          celula: ({ produtoId, produto, quantidadeVendida }) => (
            <ValorClicavel
              rotulo={`Ver de onde veio a quantidade de ${produto}: ${formatarQuantidade(quantidadeVendida)}`}
              onClick={() =>
                setNumero({
                  titulo: `Vendas de ${produto}`,
                  medida: 'rateado',
                  origem: 'PRODUTOS',
                  periodo,
                  filtro: { produtoId },
                  filtros: [`produto ${produto}`],
                })
              }
            >
              {formatarQuantidade(quantidadeVendida)}
            </ValorClicavel>
          ),
        }
      : coluna,
  )
  const consultar = useCallback(() => relatorioProdutos(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(produtos) =>
        produtos.length === 0 ? (
          VAZIO
        ) : (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`relatorio-de-produtos-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => {
                  const unidades = String(
                    formatarQuantidade(produtos.reduce((soma, produto) => soma + produto.quantidadeVendida, 0)),
                  )
                  return {
                    titulo: 'Relatório de produtos vendidos',
                    recorte: textoPeriodo(periodo),
                    indicadores: [
                      { nome: 'Produtos vendidos', valor: String(produtos.length) },
                      { nome: 'Unidades vendidas', valor: unidades },
                    ],
                    secoes: [
                      {
                        titulo: 'Produtos vendidos no período',
                        colunas: [
                          { titulo: 'Produto' },
                          { titulo: 'Quantidade vendida', numerica: true, largura: 40 },
                        ],
                        linhas: produtos.map((produto) => [
                          produto.produto,
                          formatarQuantidade(produto.quantidadeVendida),
                        ]),
                        total: ['Total', unidades],
                      },
                    ],
                  }
                }}
              />
            </div>
            <Tabela
              legenda="Produtos vendidos no período"
              colunas={colunas}
              linhas={produtos.map((produto, posicao) => ({ ...produto, posicao }))}
              chave={({ posicao }) => posicao}
            />
            {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

const COLUNAS_RANKING: Coluna<ProdutoMaisVendido>[] = [
  {
    titulo: 'Código',
    celula: ({ produtoId }) => <span className="tabular-nums">{formatarCodigo(produtoId)}</span>,
  },
  { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  { titulo: 'Categoria', celula: ({ categoria }) => categoria ?? '' },
  { titulo: 'Quantidade', numerica: true, celula: ({ totalVendido }) => totalVendido },
  {
    titulo: 'Valor dos itens',
    numerica: true,
    celula: ({ totalFaturado }) => formatarMoeda(totalFaturado),
  },
]

export function RelatorioMaisVendidos({ periodo }: { periodo: Periodo }) {
  const [numero, setNumero] = useState<Numero>()
  const colunas: Coluna<ProdutoMaisVendido>[] = COLUNAS_RANKING.map((coluna) =>
    coluna.titulo === 'Valor dos itens'
      ? {
          ...coluna,
          celula: ({ produtoId, nome, totalFaturado }) => (
            <ValorClicavel
              rotulo={`Ver de onde veio o valor de ${nome}: ${formatarMoeda(totalFaturado)}`}
              onClick={() =>
                setNumero({
                  titulo: `Vendas de ${nome}`,
                  medida: 'itens',
                  origem: 'MAIS_VENDIDOS',
                  periodo,
                  filtro: { produtoId },
                  filtros: [`produto ${nome}`],
                })
              }
            >
              {formatarMoeda(totalFaturado)}
            </ValorClicavel>
          ),
        }
      : coluna,
  )
  const consultar = useCallback(() => relatorioMaisVendidos(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(produtos) =>
        produtos.length === 0 ? (
          VAZIO
        ) : (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`mais-vendidos-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Os 10 produtos mais vendidos',
                  recorte: textoPeriodo(periodo),
                  indicadores: [],
                  secoes: [
                    {
                      titulo: 'Produtos mais vendidos',
                      colunas: [
                        { titulo: '#', numerica: true, largura: 9 },
                        { titulo: 'Código', largura: 18 },
                        { titulo: 'Produto' },
                        { titulo: 'Categoria', largura: 34 },
                        { titulo: 'Quantidade', numerica: true, largura: 22 },
                        { titulo: 'Valor dos itens', numerica: true, largura: 30 },
                      ],
                      linhas: produtos.map((produto, i) => [
                        String(i + 1),
                        formatarCodigo(produto.produtoId),
                        produto.nome,
                        produto.categoria ?? 'Sem categoria',
                        formatarQuantidade(produto.totalVendido),
                        formatarMoeda(produto.totalFaturado),
                      ]),
                    },
                  ],
                  observacao: SEM_DESCONTO,
                })}
              />
            </div>
            <Cartao titulo="Os 10 produtos mais vendidos">
              <GraficoRanking
                descricao="Quantidade vendida por produto. Os valores estão na tabela a seguir."
                medida="Quantidade vendida"
                itens={produtos.map(({ nome, totalVendido }) => ({ nome, valor: totalVendido }))}
              />
            </Cartao>
            <Tabela
              legenda="Produtos mais vendidos"
              colunas={colunas}
              linhas={produtos}
              chave={({ produtoId }) => produtoId}
            />
            {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
            <p className="text-sm text-texto-suave">{SEM_DESCONTO}</p>
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

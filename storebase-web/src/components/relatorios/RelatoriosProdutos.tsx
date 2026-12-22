import { useCallback } from 'react'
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
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { EtiquetaSituacao } from '../estoque/EtiquetaSituacao'
import { GraficoRanking } from '../graficos/GraficoRanking'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela, Vazio } from '../ui'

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
  const consultar = useCallback(() => relatorioProdutos(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(produtos) => (
        <Tabela
          legenda="Produtos vendidos no período"
          colunas={COLUNAS_PRODUTO}
          // A API não devolve o id, e dois produtos podem ter o mesmo nome.
          linhas={produtos.map((produto, posicao) => ({ ...produto, posicao }))}
          chave={({ posicao }) => posicao}
          vazio={VAZIO}
        />
      )}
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
  const consultar = useCallback(() => relatorioMaisVendidos(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(produtos) =>
        produtos.length === 0 ? (
          VAZIO
        ) : (
          <div className="flex flex-col gap-4">
            <Cartao titulo="Os 10 produtos mais vendidos">
              <GraficoRanking
                descricao="Quantidade vendida por produto. Os valores estão na tabela a seguir."
                medida="Quantidade vendida"
                itens={produtos.map(({ nome, totalVendido }) => ({ nome, valor: totalVendido }))}
              />
            </Cartao>
            <Tabela
              legenda="Produtos mais vendidos"
              colunas={COLUNAS_RANKING}
              linhas={produtos}
              chave={({ produtoId }) => produtoId}
            />
            <p className="text-sm text-texto-suave">
              O valor dos itens não considera o desconto nem os juros da venda.
            </p>
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

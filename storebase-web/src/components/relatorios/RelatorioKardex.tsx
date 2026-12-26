import { useCallback } from 'react'
import { useSearchParams } from 'react-router-dom'
import { relatorioKardex } from '../../services/relatorios'
import type { Kardex, MovimentoKardex, Periodo } from '../../types'
import { descreverMovimentoEstoque } from '../../utils/estoque'
import {
  formatarCodigo,
  formatarData,
  formatarDataHora,
  formatarMoeda,
  textoPeriodo,
} from '../../utils/formatadores'
import { BuscaProduto } from '../produtos/BuscaProduto'
import {
  Cartao,
  type Coluna,
  Indicadores,
  ResultadoConsulta,
  TabelaPaginada,
  Vazio,
} from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

/** A linha do saldo inicial só abre o histórico: não é uma entrada. */
const entrada = ({ tipo, quantidade }: MovimentoKardex) =>
  quantidade > 0 && tipo !== 'INICIAL' ? formatarQuantidade(quantidade) : ''
const saida = ({ quantidade }: MovimentoKardex) => (quantidade < 0 ? formatarQuantidade(-quantidade) : '')

const COLUNAS: Coluna<MovimentoKardex>[] = [
  { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
  { titulo: 'Movimento', celula: descreverMovimentoEstoque },
  { titulo: 'Funcionário', celula: ({ funcionario }) => funcionario ?? 'Sistema' },
  { titulo: 'Custo', numerica: true, celula: ({ custoUnitario }) => formatarMoeda(custoUnitario) },
  { titulo: 'Entrada', numerica: true, celula: entrada },
  { titulo: 'Saída', numerica: true, celula: saida },
  {
    titulo: 'Saldo',
    numerica: true,
    celula: ({ saldo }) => <span className="font-semibold">{saldo}</span>,
  },
]

/** O histórico começa quando a loja passa a usar a v2.7, e a data muda de produto para produto. */
const comoLer = ({ historicoDesde }: Kardex) =>
  (historicoDesde ? `O histórico deste produto começa em ${formatarData(historicoDesde)}. ` : '') +
  'O saldo inicial mais as entradas menos as saídas dá o saldo final. O custo é o do cadastro ou o da nota na hora do movimento, e não um custo médio.'

/** O produto fica no endereço, para o Estoque e a Movimentação abrirem direto o kardex dele. */
export function RelatorioKardex({ periodo }: { periodo: Periodo }) {
  const [parametros, setParametros] = useSearchParams()
  const produtoId = Number(parametros.get('produto'))
  return (
    <div className="flex flex-col gap-4">
      <Cartao className="print:hidden">
        <BuscaProduto
          rotulo="Produto"
          autoFocus={!produtoId}
          aoEscolher={({ id }) => setParametros({ produto: String(id) })}
        />
      </Cartao>
      {produtoId > 0 ? (
        <Resultado produtoId={produtoId} periodo={periodo} />
      ) : (
        <Vazio titulo="Escolha o produto" descricao="O kardex mostra cada entrada e saída dele." />
      )}
    </div>
  )
}


function Resultado({ produtoId, periodo }: { produtoId: number; periodo: Periodo }) {
  const consultar = useCallback(() => relatorioKardex(produtoId, periodo), [produtoId, periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(kardex) => {
        const indicadores = [
          { nome: 'Saldo inicial', valor: formatarQuantidade(kardex.saldoInicial) },
          { nome: 'Entradas', valor: formatarQuantidade(kardex.entradas) },
          { nome: 'Saídas', valor: formatarQuantidade(kardex.saidas) },
          { nome: 'Saldo final', valor: formatarQuantidade(kardex.saldoFinal) },
        ]
        return (
          <div className="flex flex-col gap-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-lg font-semibold">
                {formatarCodigo(kardex.produtoId)} {kardex.produto}
                <span className="block text-sm font-normal text-texto-suave">
                  Referência {kardex.codigo}
                </span>
              </h2>
              <BotoesRelatorio
                arquivo={`kardex-${formatarCodigo(kardex.produtoId)}-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Kardex do produto',
                  recorte: `${formatarCodigo(kardex.produtoId)} ${kardex.produto}. ${textoPeriodo(periodo)}`,
                  indicadores,
                  secoes: [
                    {
                      titulo: 'Entradas e saídas',
                      colunas: [
                        { titulo: 'Data', largura: 28 },
                        { titulo: 'Movimento' },
                        { titulo: 'Funcionário', largura: 32 },
                        { titulo: 'Custo', numerica: true, largura: 22 },
                        { titulo: 'Entrada', numerica: true, largura: 17 },
                        { titulo: 'Saída', numerica: true, largura: 15 },
                        { titulo: 'Saldo', numerica: true, largura: 15 },
                      ],
                      linhas: kardex.movimentos.map((movimento) => [
                        formatarDataHora(movimento.data),
                        descreverMovimentoEstoque(movimento),
                        movimento.funcionario ?? 'Sistema',
                        formatarMoeda(movimento.custoUnitario),
                        entrada(movimento),
                        saida(movimento),
                        formatarQuantidade(movimento.saldo),
                      ]),
                      total: [
                        'Total',
                        '',
                        '',
                        '',
                        formatarQuantidade(kardex.entradas),
                        formatarQuantidade(kardex.saidas),
                        formatarQuantidade(kardex.saldoFinal),
                      ],
                      vazio: 'Nenhum movimento no período.',
                    },
                  ],
                  observacao: comoLer(kardex),
                })}
              />
            </div>
            <Indicadores itens={indicadores} />
            <TabelaPaginada
              // Outro produto começa na primeira página.
              key={`${produtoId}-${periodo.dataInicio}-${periodo.dataFim}`}
              legenda="Entradas e saídas do produto"
              colunas={COLUNAS}
              linhas={kardex.movimentos}
              chave={({ id }) => id}
              vazio={<Vazio titulo="Nenhum movimento no período" />}
            />
            <p className="text-sm text-texto-suave">{comoLer(kardex)}</p>
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

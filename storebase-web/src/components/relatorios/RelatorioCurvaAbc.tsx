import { useCallback, useState } from 'react'
import { relatorioCurvaAbc } from '../../services/relatorios'
import type { ClasseAbc, Periodo, ProdutoCurvaAbc } from '../../types'
import {
  formatarCodigo,
  formatarMoeda,
  formatarParticipacao,
  textoPeriodo,
} from '../../utils/formatadores'
import {
  type Coluna,
  Etiqueta,
  Indicadores,
  ResultadoConsulta,
  Tabela,
  type TomEtiqueta,
  Vazio,
} from '../ui'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { BotoesRelatorio } from './BotoesRelatorio'
import { formatarQuantidade } from '../../utils/quantidade'

const TONS: Record<ClasseAbc, TomEtiqueta> = { A: 'sucesso', B: 'aviso', C: 'neutro' }

const COMO_LER =
  'A classe A reúne os produtos que somam até 80% do faturamento, a B, até 95%, e a C, o resto. O produto que cruza o corte fica na classe de cima. O faturamento já tem o desconto e as devoluções, sem os impostos somados e os juros. A classe do lucro usa os mesmos cortes sobre o faturamento menos o custo do que foi vendido. D reúne os ativos que não venderam no período.'

/** A API manda o percentual, e o formatador recebe a parte e o total. */
const percentual = (valor: number) => formatarParticipacao(valor, 100)

const contarProdutos = (quantidade: number) =>
  `${quantidade} ${quantidade === 1 ? 'produto' : 'produtos'}`

const textoLucro = (lucro: number | null) => (lucro === null ? 'sem custo' : formatarMoeda(lucro))

const COLUNAS: Coluna<ProdutoCurvaAbc>[] = [
  { titulo: 'Classe', celula: ({ classe }) => <Etiqueta tom={TONS[classe]}>{classe}</Etiqueta> },
  {
    titulo: 'Código',
    celula: ({ id }) => <span className="tabular-nums">{formatarCodigo(id)}</span>,
  },
  { titulo: 'Produto', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  { titulo: 'Categoria', celula: ({ categoria }) => categoria ?? '' },
  { titulo: 'Quantidade', numerica: true, celula: ({ quantidade }) => quantidade },
  { titulo: 'Faturamento', numerica: true, celula: ({ total }) => formatarMoeda(total) },
  {
    titulo: 'Participação',
    numerica: true,
    celula: ({ participacao }) => percentual(participacao),
  },
  { titulo: 'Acumulado', numerica: true, celula: ({ acumulado }) => percentual(acumulado) },
  { titulo: 'Lucro', numerica: true, celula: ({ lucro }) => textoLucro(lucro) },
  {
    titulo: 'Classe do lucro',
    celula: ({ classeLucro }) => classeLucro && <Etiqueta tom={TONS[classeLucro]}>{classeLucro}</Etiqueta>,
  },
]

export function RelatorioCurvaAbc({ periodo }: { periodo: Periodo }) {
  const [numero, setNumero] = useState<Numero>()
  const colunas: Coluna<ProdutoCurvaAbc>[] = COLUNAS.map((coluna) =>
    coluna.titulo === 'Faturamento'
      ? {
          ...coluna,
          celula: ({ id, nome, total }) => (
            <ValorClicavel
              rotulo={`Ver de onde veio o faturamento de ${nome}: ${formatarMoeda(total)}`}
              onClick={() =>
                setNumero({
                  titulo: `Vendas de ${nome}`,
                  medida: 'rateado',
                  origem: 'CURVA_ABC',
                  periodo,
                  filtro: { produtoId: id },
                  filtros: [`produto ${nome}`],
                })
              }
            >
              {formatarMoeda(total)}
            </ValorClicavel>
          ),
        }
      : coluna,
  )
  const consultar = useCallback(() => relatorioCurvaAbc(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {({ total, classes, produtos, semGiro }) =>
        produtos.length === 0 && semGiro.length === 0 ? (
          <Vazio titulo="Nenhum produto vendido no período" />
        ) : (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`curva-abc-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Curva ABC de produtos',
                  recorte: textoPeriodo(periodo),
                  indicadores: classes.map((resumo) => ({
                    nome: `Classe ${resumo.classe}`,
                    valor: formatarMoeda(resumo.total),
                    detalhe: `${contarProdutos(resumo.quantidadeProdutos)}, ${percentual(resumo.participacao)}`,
                  })),
                  secoes: [
                    {
                      titulo: 'Produtos por faturamento',
                      colunas: [
                        { titulo: 'Classe', largura: 14 },
                        { titulo: 'Código', largura: 16 },
                        { titulo: 'Produto' },
                        { titulo: 'Quantidade', numerica: true, largura: 21 },
                        { titulo: 'Faturamento', numerica: true, largura: 30 },
                        { titulo: 'Participação', numerica: true, largura: 23 },
                        { titulo: 'Acumulado', numerica: true, largura: 21 },
                        { titulo: 'Lucro', numerica: true, largura: 28 },
                      ],
                      linhas: produtos.map((produto) => [
                        produto.classe,
                        formatarCodigo(produto.id),
                        produto.nome,
                        formatarQuantidade(produto.quantidade),
                        formatarMoeda(produto.total),
                        percentual(produto.participacao),
                        percentual(produto.acumulado),
                        produto.classeLucro ? `${textoLucro(produto.lucro)} (${produto.classeLucro})` : 'sem custo',
                      ]),
                      total: ['Total', '', '', '', formatarMoeda(total), '', '', ''],
                    },
                    {
                      titulo: 'Sem giro (classe D)',
                      colunas: [{ titulo: 'Código', largura: 20 }, { titulo: 'Produto' }],
                      linhas: semGiro.map((p) => [formatarCodigo(p.id), p.novo ? `${p.nome} (novo)` : p.nome]),
                      vazio: 'Todos os produtos ativos venderam no período.',
                    },
                  ],
                  observacao: COMO_LER,
                })}
              />
            </div>
            <Indicadores
              itens={classes.map((resumo) => ({
                nome: `Classe ${resumo.classe}`,
                valor: formatarMoeda(resumo.total),
                detalhe: `${contarProdutos(resumo.quantidadeProdutos)}, ${percentual(resumo.participacao)} do faturamento`,
              }))}
            />
            <Tabela
              legenda="Curva ABC de produtos"
              colunas={colunas}
              linhas={produtos}
              chave={({ id }) => id}
            />
            {semGiro.length > 0 && (
              <section aria-label="Produtos sem giro">
                <h3 className="mb-2 font-semibold">
                  Sem venda no período: {contarProdutos(semGiro.length)} (D, sem giro, ou Novo)
                </h3>
                <Tabela
                  legenda="Produtos sem giro"
                  colunas={[
                    { titulo: 'Classe', celula: (p) => <Etiqueta tom={p.novo ? 'info' : 'erro'}>{p.novo ? 'Novo' : 'D'}</Etiqueta> },
                    { titulo: 'Código', celula: (p) => <span className="tabular-nums">{formatarCodigo(p.id)}</span> },
                    { titulo: 'Produto', celula: (p) => <span className="font-medium">{p.nome}</span> },
                    { titulo: 'Categoria', celula: (p) => p.categoria ?? '' },
                  ]}
                  linhas={semGiro}
                  chave={(p) => p.id}
                />
              </section>
            )}
            <p className="text-sm text-texto-suave">{COMO_LER}</p>
            {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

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

const TONS: Record<ClasseAbc, TomEtiqueta> = { A: 'sucesso', B: 'aviso', C: 'neutro' }

const COMO_LER =
  'A classe A reúne os produtos que somam até 80% do faturamento, a B, até 95%, e a C, o resto. O produto que cruza o corte fica na classe de cima. O faturamento já tem o desconto e as devoluções, sem os impostos somados e os juros.'

/** A API manda o percentual, e o formatador recebe a parte e o total. */
const percentual = (valor: number) => formatarParticipacao(valor, 100)

const contarProdutos = (quantidade: number) =>
  `${quantidade} ${quantidade === 1 ? 'produto' : 'produtos'}`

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
      {({ total, classes, produtos }) =>
        produtos.length === 0 ? (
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
                      ],
                      linhas: produtos.map((produto) => [
                        produto.classe,
                        formatarCodigo(produto.id),
                        produto.nome,
                        String(produto.quantidade),
                        formatarMoeda(produto.total),
                        percentual(produto.participacao),
                        percentual(produto.acumulado),
                      ]),
                      total: ['Total', '', '', '', formatarMoeda(total), '', ''],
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
            <p className="text-sm text-texto-suave">{COMO_LER}</p>
            {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
          </div>
        )
      }
    </ResultadoConsulta>
  )
}

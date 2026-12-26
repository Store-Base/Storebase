import { useCallback } from 'react'
import { relatorioServicos } from '../../services/relatorios'
import type { Periodo, RelatorioServicos as Dados } from '../../types'
import { formatarCodigo, formatarData, formatarMoeda, textoPeriodo } from '../../utils/formatadores'
import { type Coluna, Indicadores, ResultadoConsulta, TabelaPaginada, Vazio } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'

type Linha = Dados['linhas'][number]

const origem = ({ ordemId }: Linha) => (ordemId ? `OS ${formatarCodigo(ordemId)}` : 'NFS-e manual')
const nota = ({ notas, receita }: Linha) =>
  notas ? `NFS-e ${notas}${receita ? '' : ', sem cobrança'}` : 'Sem nota'
const iss = ({ iss, notas }: Linha) =>
  iss === null ? 'Sem alíquota' : `${formatarMoeda(iss)}${notas ? '' : ' (previsto)'}`

const COLUNAS: Coluna<Linha>[] = [
  { titulo: 'Data', celula: ({ data }) => formatarData(data) },
  { titulo: 'Origem', celula: origem },
  { titulo: 'Cliente', celula: ({ cliente }) => cliente },
  { titulo: 'Serviço', celula: ({ descricao }) => descricao },
  { titulo: 'Nota', celula: nota },
  { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  { titulo: 'ISS', numerica: true, celula: iss },
]

/** A mão de obra, separada das peças, que já estão no relatório de vendas. */
export function RelatorioServicos({ periodo }: { periodo: Periodo }) {
  const consultar = useCallback(() => relatorioServicos(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) => {
        const indicadores = [
          { nome: 'Receita de serviços', valor: formatarMoeda(dados.receita), detalhe: 'a mesma do DRE' },
          { nome: 'ISS das notas', valor: formatarMoeda(dados.issDasNotas), detalhe: 'simulado' },
          {
            nome: 'ISS previsto sem nota',
            valor: formatarMoeda(dados.issPrevisto),
            detalhe: dados.semAliquota
              ? `${dados.semAliquota} sem alíquota, fora da soma`
              : 'pelas alíquotas cadastradas',
          },
        ]
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`relatorio-de-servicos-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Relatório de serviços',
                  recorte: textoPeriodo(periodo),
                  indicadores,
                  secoes: [
                    {
                      titulo: 'Serviços',
                      colunas: COLUNAS.map(({ titulo, numerica }) => ({ titulo, numerica })),
                      linhas: dados.linhas.map((linha) => [
                        formatarData(linha.data),
                        origem(linha),
                        linha.cliente,
                        linha.descricao,
                        nota(linha),
                        formatarMoeda(linha.valor),
                        iss(linha),
                      ]),
                    },
                  ],
                })}
              />
            </div>
            <Indicadores itens={indicadores} />
            <TabelaPaginada
              ajustavel
              legenda="Serviços"
              colunas={COLUNAS}
              linhas={dados.linhas}
              chave={(linha) => `${linha.data}-${linha.ordemId}-${linha.notas}-${linha.descricao}`}
              vazio={<Vazio titulo="Nenhum serviço no período" />}
            />
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

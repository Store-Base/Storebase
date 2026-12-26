import { useCallback, useState } from 'react'
import { relatorioClientes, relatorioFaturamento } from '../../services/relatorios'
import type { ClienteCompras, FaturamentoMes, Periodo } from '../../types'
import { completarAno, dataIso } from '../../utils/datas'
import { formatarDocumento } from '../../utils/documento'
import { formatarMoeda, textoPeriodo } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { ValorClicavel } from '../analise/ValorClicavel'
import { GraficoValores } from '../graficos/GraficoValores'
import { Cartao, type Coluna, Indicadores, ResultadoConsulta, Tabela } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'

const COLUNAS_MES: Coluna<FaturamentoMes>[] = [
  { titulo: 'Mês', celula: ({ mes }) => mes },
  {
    titulo: 'Receita bruta',
    numerica: true,
    celula: ({ receitaBruta }) => formatarMoeda(receitaBruta),
  },
  {
    titulo: 'Receita líquida',
    numerica: true,
    celula: ({ receitaLiquida }) => formatarMoeda(receitaLiquida),
  },
]

const MESES = 'Jan Fev Mar Abr Mai Jun Jul Ago Set Out Nov Dez'.split(' ')

export function RelatorioFaturamentoAno({ ano }: { ano: number }) {
  const [numero, setNumero] = useState<Numero>()
  /** De janeiro a dezembro, ou só o mês pedido. */
  const explicar = (medida: 'bruto' | 'liquido', mes?: number) => {
    const inicio = new Date(ano, mes ?? 0, 1)
    const fim = new Date(ano, mes === undefined ? 12 : mes + 1, 0)
    setNumero({
      titulo: `Receita ${medida === 'bruto' ? 'bruta' : 'líquida'} ${mes === undefined ? `de ${ano}` : `de ${MESES[mes]}/${ano}`}`,
      medida,
      origem: 'FATURAMENTO',
      periodo: { dataInicio: dataIso(inicio), dataFim: dataIso(fim) },
    })
  }
  const colunasMes: Coluna<FaturamentoMes>[] = COLUNAS_MES.map((coluna, i) => {
    if (i === 0) return coluna
    const [campo, medida] = i === 1 ? (['receitaBruta', 'bruto'] as const) : (['receitaLiquida', 'liquido'] as const)
    return {
      ...coluna,
      celula: (linha) => (
        <ValorClicavel
          rotulo={`Ver de onde veio ${coluna.titulo} de ${linha.mes}: ${formatarMoeda(linha[campo])}`}
          onClick={() => explicar(medida, MESES.indexOf(linha.mes))}
        >
          {formatarMoeda(linha[campo])}
        </ValorClicavel>
      ),
    }
  })
  const consultar = useCallback(() => relatorioFaturamento(ano), [ano])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) => {
        const meses = completarAno(dados, ano)
        const somar = (campo: 'receitaBruta' | 'receitaLiquida') =>
          dados.reduce((soma, mes) => soma + mes[campo], 0)
        const bruta = formatarMoeda(somar('receitaBruta'))
        const liquida = formatarMoeda(somar('receitaLiquida'))
        const indicadores = [
          { nome: `Receita bruta em ${ano}`, valor: bruta, detalhe: 'antes do desconto' },
          { nome: `Receita líquida em ${ano}`, valor: liquida, detalhe: 'com desconto, impostos somados e juros' },
        ]
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`relatorio-de-faturamento-${ano}`}
                montar={() => ({
                  titulo: 'Relatório de faturamento',
                  recorte: `Ano de ${ano}`,
                  indicadores,
                  grafico: {
                    titulo: 'Receita líquida por mês',
                    pontos: meses.map(({ mes, receitaLiquida }) => ({
                      nome: mes,
                      valor: receitaLiquida,
                    })),
                  },
                  secoes: [
                    {
                      titulo: 'Faturamento por mês',
                      colunas: [
                        { titulo: 'Mês' },
                        { titulo: 'Receita bruta', numerica: true },
                        { titulo: 'Receita líquida', numerica: true },
                      ],
                      linhas: meses.map((item) => [
                        item.mes,
                        formatarMoeda(item.receitaBruta),
                        formatarMoeda(item.receitaLiquida),
                      ]),
                      total: ['Total', bruta, liquida],
                    },
                  ],
                })}
              />
            </div>
            <Indicadores
              itens={indicadores.map((item, i) => ({ ...item, aoClicar: () => explicar(i === 0 ? 'bruto' : 'liquido') }))}
            />
            <Cartao titulo={`Faturamento por mês em ${ano}`}>
              <GraficoValores
                descricao={`Faturamento por mês em ${ano}. Os valores estão na tabela a seguir.`}
                rotulos={meses.map(({ mes }) => mes)}
                series={[
                  {
                    nome: 'Receita bruta',
                    valores: meses.map(({ receitaBruta }) => receitaBruta),
                    cor: 'laranja',
                  },
                  {
                    nome: 'Receita líquida',
                    valores: meses.map(({ receitaLiquida }) => receitaLiquida),
                    cor: 'azul',
                  },
                ]}
              />
            </Cartao>
            <Tabela
              legenda={`Faturamento por mês em ${ano}`}
              colunas={colunasMes}
              linhas={meses}
              chave={({ mes }) => mes}
            />
            {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

const COLUNAS_CLIENTE: Coluna<ClienteCompras>[] = [
  { titulo: 'Cliente', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
  {
    titulo: 'CPF ou CNPJ',
    celula: ({ cpf }) => <span className="tabular-nums">{formatarDocumento(cpf)}</span>,
  },
  { titulo: 'Compras', numerica: true, celula: ({ qtdCompras }) => qtdCompras },
  {
    titulo: 'Total gasto',
    numerica: true,
    celula: ({ totalCompras }) => formatarMoeda(totalCompras),
  },
]

export function RelatorioClientesPeriodo({ periodo }: { periodo: Periodo }) {
  const [numero, setNumero] = useState<Numero>()
  const colunas: Coluna<ClienteCompras>[] = COLUNAS_CLIENTE.map((coluna) =>
    coluna.titulo === 'Total gasto'
      ? {
          ...coluna,
          celula: ({ nome, cpf, totalCompras }) => (
            <ValorClicavel
              rotulo={`Ver de onde veio o total de ${nome}: ${formatarMoeda(totalCompras)}`}
              onClick={() =>
                setNumero({
                  titulo: `Compras de ${nome}`,
                  medida: 'liquido',
                  origem: 'CLIENTES',
                  periodo,
                  filtro: { documento: cpf },
                  filtros: [`cliente ${nome}`],
                })
              }
            >
              {formatarMoeda(totalCompras)}
            </ValorClicavel>
          ),
        }
      : coluna,
  )
  const consultar = useCallback(() => relatorioClientes(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(clientes) => (
        <div className="flex flex-col gap-4">
          <div className="ml-auto print:hidden">
            <BotoesRelatorio
              arquivo={`relatorio-de-clientes-${periodo.dataInicio}-a-${periodo.dataFim}`}
              montar={() => {
                const compras = clientes.reduce((soma, cliente) => soma + cliente.qtdCompras, 0)
                const total = formatarMoeda(
                  clientes.reduce((soma, cliente) => soma + cliente.totalCompras, 0),
                )
                return {
                  titulo: 'Relatório de clientes',
                  recorte: textoPeriodo(periodo),
                  indicadores: [
                    {
                      nome: 'Clientes que compraram',
                      valor: String(clientes.filter(({ qtdCompras }) => qtdCompras > 0).length),
                    },
                    { nome: 'Compras', valor: String(compras) },
                    { nome: 'Total gasto', valor: total },
                  ],
                  secoes: [
                    {
                      titulo: 'Compras por cliente',
                      colunas: [
                        { titulo: 'Cliente' },
                        { titulo: 'CPF ou CNPJ' },
                        { titulo: 'Compras', numerica: true },
                        { titulo: 'Total gasto', numerica: true },
                      ],
                      linhas: clientes.map((cliente) => [
                        cliente.nome,
                        formatarDocumento(cliente.cpf),
                        String(cliente.qtdCompras),
                        formatarMoeda(cliente.totalCompras),
                      ]),
                      total: ['Total', '', String(compras), total],
                    },
                  ],
                }
              }}
            />
          </div>
          <Tabela
            legenda="Compras por cliente"
            colunas={colunas}
            linhas={clientes}
            chave={({ cpf }) => cpf}
          />
          {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
        </div>
      )}
    </ResultadoConsulta>
  )
}

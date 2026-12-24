import { useCallback, useMemo, useState } from 'react'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  CaixaMarcar,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Indicadores,
  ResultadoConsulta,
  Tabela,
  Vazio,
} from '../components/ui'
import { useLocal } from '../hooks/useLocal'
import { relatorioComparativo } from '../services/relatorios'
import type { LinhaComparativo, Periodo } from '../types'
import { dataIso, erroPeriodo } from '../utils/datas'
import { formatarMoeda, formatarParticipacao, textoPeriodo } from '../utils/formatadores'

type Numeros = Pick<
  LinhaComparativo,
  | 'vendas'
  | 'faturamento'
  | 'desconto'
  | 'devolvido'
  | 'itens'
  | 'estoque'
  | 'valorEstoque'
  | 'abaixoDoMinimo'
>

interface Linha extends Numeros {
  chave: string
  empresa: string
  loja: string
  total: boolean
}

const ZERO: Numeros = {
  vendas: 0,
  faturamento: 0,
  desconto: 0,
  devolvido: 0,
  itens: 0,
  estoque: 0,
  valorEstoque: 0,
  abaixoDoMinimo: 0,
}

const CAMPOS = Object.keys(ZERO) as (keyof Numeros)[]

/** Soma em centavos, para os reais não acumularem erro. */
function somar(linhas: Numeros[]): Numeros {
  const soma = { ...ZERO }
  for (const campo of CAMPOS) {
    soma[campo] = linhas.reduce((total, linha) => total + Math.round(linha[campo] * 100), 0) / 100
  }
  return soma
}

const ticket = ({ faturamento, vendas }: Numeros) => (vendas ? faturamento / vendas : 0)

/** As lojas de cada empresa e, quando há mais de uma, o total dela; no fim, o total geral. */
function montarLinhas(dados: LinhaComparativo[]): Linha[] {
  const empresas = new Map<number, LinhaComparativo[]>()
  for (const linha of dados) {
    empresas.set(linha.empresaId, [...(empresas.get(linha.empresaId) ?? []), linha])
  }
  const linhas = [...empresas.values()].flatMap((lojas) => {
    const daEmpresa: Linha[] = lojas.map((linha) => ({
      ...linha,
      chave: `${linha.empresaId}-${linha.lojaId}`,
      loja: linha.lojaAtiva ? linha.loja : `${linha.loja} (inativa)`,
      total: false,
    }))
    if (lojas.length > 1) {
      const { empresaId, empresa } = lojas[0]
      daEmpresa.push({
        ...somar(lojas),
        chave: `${empresaId}-total`,
        empresa,
        loja: 'Total da empresa',
        total: true,
      })
    }
    return daEmpresa
  })
  if (dados.length > 1) {
    linhas.push({ ...somar(dados), chave: 'geral', empresa: 'Total geral', loja: '', total: true })
  }
  return linhas
}

const celula = (texto: string | number, linha: Linha) =>
  linha.total ? <strong>{texto}</strong> : texto

const COLUNAS: Coluna<Linha>[] = [
  { titulo: 'Empresa', celula: (linha) => celula(linha.empresa, linha) },
  { titulo: 'Loja', celula: (linha) => celula(linha.loja, linha) },
  { titulo: 'Vendas', numerica: true, celula: (linha) => celula(linha.vendas, linha) },
  {
    titulo: 'Faturamento',
    numerica: true,
    celula: (linha) => celula(formatarMoeda(linha.faturamento), linha),
  },
  {
    titulo: 'Ticket médio',
    numerica: true,
    celula: (linha) => celula(formatarMoeda(ticket(linha)), linha),
  },
  { titulo: 'Itens vendidos', numerica: true, celula: (linha) => celula(linha.itens, linha) },
  {
    titulo: 'Descontos',
    numerica: true,
    celula: (linha) => celula(formatarMoeda(linha.desconto), linha),
  },
  {
    titulo: 'Devolvido',
    numerica: true,
    celula: (linha) => celula(formatarMoeda(linha.devolvido), linha),
  },
  { titulo: 'Estoque (un.)', numerica: true, celula: (linha) => celula(linha.estoque, linha) },
  {
    titulo: 'Estoque (custo)',
    numerica: true,
    celula: (linha) => celula(formatarMoeda(linha.valorEstoque), linha),
  },
  {
    titulo: 'Abaixo do mínimo',
    numerica: true,
    celula: (linha) => celula(linha.abaixoDoMinimo, linha),
  },
]

/** Empresas e lojas lado a lado. */
export default function Comparativo() {
  const { empresas } = useLocal()
  const [periodo, setPeriodo] = useState<Periodo>(() => {
    const hoje = new Date()
    return { dataInicio: `${hoje.getFullYear()}-01-01`, dataFim: dataIso(hoje) }
  })
  const [fora, setFora] = useState<number[]>([])
  const escolhidas = useMemo(
    () => empresas.filter(({ id }) => !fora.includes(id)).map(({ id }) => id),
    [empresas, fora],
  )
  const erro =
    erroPeriodo(periodo) ?? (fora.length && !escolhidas.length ? 'Marque uma empresa.' : undefined)

  return (
    <div className="flex flex-col gap-4">
      <Cartao className="print:hidden">
        <div className="flex flex-wrap items-end gap-6">
          <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
          {empresas.length > 1 && (
            <fieldset className="flex flex-wrap items-center gap-4">
              <legend className="text-sm font-medium">Empresas</legend>
              {empresas.map(({ id, nome }) => (
                <CaixaMarcar
                  key={id}
                  rotulo={nome}
                  checked={!fora.includes(id)}
                  onChange={(evento) =>
                    setFora(
                      evento.target.checked ? fora.filter((outro) => outro !== id) : [...fora, id],
                    )
                  }
                />
              ))}
            </fieldset>
          )}
        </div>
      </Cartao>

      {erro ? <Vazio titulo={erro} /> : <Resultado periodo={periodo} empresas={escolhidas} />}
    </div>
  )
}

function Resultado({ periodo, empresas }: { periodo: Periodo; empresas: number[] }) {
  const consultar = useCallback(
    () => relatorioComparativo(periodo, empresas),
    [periodo, empresas],
  )
  return (
    <ResultadoConsulta consultar={consultar}>
      {({ linhas: dados }) => {
        const geral = somar(dados)
        const linhas = montarLinhas(dados)
        const maior = Math.max(0, ...dados.map((linha) => linha.faturamento))
        const nome = (linha: LinhaComparativo) => `${linha.empresa} · ${linha.loja}`
        const indicadores = [
          {
            nome: 'Faturamento',
            valor: formatarMoeda(geral.faturamento),
            detalhe: 'sem o devolvido',
          },
          { nome: 'Vendas', valor: String(geral.vendas) },
          { nome: 'Ticket médio', valor: formatarMoeda(ticket(geral)), detalhe: 'por venda' },
          {
            nome: 'Estoque pelo custo',
            valor: formatarMoeda(geral.valorEstoque),
            detalhe: `${geral.estoque} unidades agora`,
          },
        ]
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`comparativo-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Comparativo de empresas e lojas',
                  recorte: textoPeriodo(periodo),
                  indicadores,
                  grafico: {
                    titulo: 'Faturamento por loja',
                    pontos: dados.map((linha) => ({ nome: nome(linha), valor: linha.faturamento })),
                  },
                  secoes: [
                    {
                      titulo: 'Vendas do período',
                      colunas: [
                        { titulo: 'Empresa e loja' },
                        { titulo: 'Vendas', numerica: true, largura: 17 },
                        { titulo: 'Faturamento', numerica: true, largura: 28 },
                        { titulo: 'Ticket médio', numerica: true, largura: 25 },
                        { titulo: 'Itens', numerica: true, largura: 15 },
                        { titulo: 'Descontos', numerica: true, largura: 23 },
                        { titulo: 'Devolvido', numerica: true, largura: 23 },
                      ],
                      linhas: linhas.map((linha) => [
                        [linha.empresa, linha.loja].filter(Boolean).join(' · '),
                        String(linha.vendas),
                        formatarMoeda(linha.faturamento),
                        formatarMoeda(ticket(linha)),
                        String(linha.itens),
                        formatarMoeda(linha.desconto),
                        formatarMoeda(linha.devolvido),
                      ]),
                    },
                    {
                      titulo: 'Estoque de agora',
                      colunas: [
                        { titulo: 'Empresa e loja' },
                        { titulo: 'Unidades', numerica: true, largura: 25 },
                        { titulo: 'Pelo custo', numerica: true, largura: 35 },
                        { titulo: 'Abaixo do mínimo', numerica: true, largura: 35 },
                      ],
                      linhas: linhas.map((linha) => [
                        [linha.empresa, linha.loja].filter(Boolean).join(' · '),
                        String(linha.estoque),
                        formatarMoeda(linha.valorEstoque),
                        String(linha.abaixoDoMinimo),
                      ]),
                    },
                  ],
                })}
              />
            </div>
            <Indicadores itens={indicadores} />
            {maior > 0 && (
              <Cartao titulo="Faturamento por loja">
                <ul className="flex flex-col gap-3">
                  {dados.map((linha) => (
                    <li key={`${linha.empresaId}-${linha.lojaId}`} className="text-sm">
                      <div className="flex flex-wrap justify-between gap-x-4">
                        <span>{nome(linha)}</span>
                        <span className="tabular-nums">
                          {formatarMoeda(linha.faturamento)} (
                          {formatarParticipacao(linha.faturamento, geral.faturamento)})
                        </span>
                      </div>
                      <div aria-hidden className="h-2 rounded bg-rebaixado">
                        <div
                          className="h-full rounded bg-primaria"
                          style={{ width: `${Math.max(0, (linha.faturamento / maior) * 100)}%` }}
                        />
                      </div>
                    </li>
                  ))}
                </ul>
              </Cartao>
            )}
            <Cartao>
              <Tabela
                legenda="Comparativo por empresa e loja"
                colunas={COLUNAS}
                linhas={linhas}
                chave={(linha) => linha.chave}
              />
            </Cartao>
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}

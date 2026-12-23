import type { FaturamentoMes, Periodo } from '../types'

/** AAAA-MM-DD no fuso do navegador, e não em UTC. */
export function dataIso(data: Date): string {
  const mes = String(data.getMonth() + 1).padStart(2, '0')
  const dia = String(data.getDate()).padStart(2, '0')
  return `${data.getFullYear()}-${mes}-${dia}`
}

function somarDias(data: Date, dias: number): Date {
  return new Date(data.getFullYear(), data.getMonth(), data.getDate() + dias)
}

/** Os últimos dias, com o de hoje. */
export function ultimosDias(dias: number, hoje = new Date()): Periodo {
  return { dataInicio: dataIso(somarDias(hoje, 1 - dias)), dataFim: dataIso(hoje) }
}

/** AAAA-MM-DD depois de hoje. */
export function ehFutura(data: string): boolean {
  return data > dataIso(new Date())
}

export function erroPeriodo({ dataInicio, dataFim }: Periodo): string | undefined {
  if (!dataInicio || !dataFim) return 'Informe as duas datas.'
  return dataInicio > dataFim ? 'A data inicial não pode passar da final.' : undefined
}

/** De AAAA-MM para "dezembro de 2026". */
export function nomeMes(mes: string): string {
  return new Date(`${mes}-01T00:00`).toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' })
}

/** Recebe e devolve AAAA-MM. */
export function mesAnterior(mes: string): string {
  const [ano, numero] = mes.split('-').map(Number)
  return dataIso(new Date(ano, numero - 2, 1)).slice(0, 7)
}

const MESES_INGLES = 'Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec'.split(' ')
const MESES = 'Jan Fev Mar Abr Mai Jun Jul Ago Set Out Nov Dez'.split(' ')

/** A API devolve só os meses com venda, com o nome em inglês. Completa até dezembro ou até hoje. */
export function completarAno(
  meses: FaturamentoMes[],
  ano: number,
  hoje = new Date(),
): FaturamentoMes[] {
  const ultimo = Math.max(
    ano === hoje.getFullYear() ? hoje.getMonth() : 11,
    ...meses.map(({ mes }) => MESES_INGLES.indexOf(mes)),
  )
  return MESES.slice(0, ultimo + 1).map((mes, i) => ({
    receitaBruta: 0,
    receitaLiquida: 0,
    ...meses.find((item) => item.mes === MESES_INGLES[i]),
    mes,
  }))
}

const DIAS_POR_DIA = 31
const MESES_POR_MES = 24

/**
 * Vendas ao longo do período, com zero onde não houve venda. Por dia até 31 dias, por mês
 * até 24 meses e por ano daí em diante, para o gráfico continuar legível.
 */
export function evolucaoDasVendas(
  porDia: { data: string; total: number }[],
  { dataInicio, dataFim }: Periodo,
): { passo: 'dia' | 'mês' | 'ano'; pontos: { nome: string; valor: number }[] } {
  const inicio = new Date(`${dataInicio}T00:00`)
  const dias = Math.round((new Date(`${dataFim}T00:00`).getTime() - inicio.getTime()) / 864e5) + 1
  const [ano, mes] = dataInicio.split('-').map(Number)
  const [anoFim, mesFim] = dataFim.split('-').map(Number)
  const meses = (anoFim - ano) * 12 + mesFim - mes + 1

  // Cada ponto soma os dias cuja data começa com a chave dele.
  const ponto = (chave: string, nome: string) => ({
    nome,
    valor: porDia
      .filter(({ data }) => data.startsWith(chave))
      .reduce((soma, { total }) => soma + total, 0),
  })

  if (dias <= DIAS_POR_DIA) {
    return {
      passo: 'dia',
      pontos: Array.from({ length: dias }, (_, i) => {
        const chave = dataIso(somarDias(inicio, i))
        return ponto(chave, chave.slice(5).split('-').reverse().join('/'))
      }),
    }
  }
  if (meses <= MESES_POR_MES) {
    return {
      passo: 'mês',
      pontos: Array.from({ length: meses }, (_, i) => {
        const data = new Date(ano, mes - 1 + i, 1)
        const nome = `${MESES[data.getMonth()]}/${String(data.getFullYear()).slice(2)}`
        return ponto(dataIso(data).slice(0, 7), nome)
      }),
    }
  }
  const primeiro = Number(porDia[0]?.data.slice(0, 4) ?? anoFim)
  const ultimo = Number(porDia.at(-1)?.data.slice(0, 4) ?? anoFim)
  return {
    passo: 'ano',
    pontos: Array.from({ length: ultimo - primeiro + 1 }, (_, i) =>
      ponto(String(primeiro + i), String(primeiro + i)),
    ),
  }
}

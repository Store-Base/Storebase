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

/**
 * A API devolve só os dias com venda, em MM-DD. Completa os 7 dias com zero, para a linha não
 * ligar dois dias distantes como se fossem seguidos.
 */
export function completarSemana(pontos: { data: string; total: number }[], hoje = new Date()) {
  const chave = (data: Date) => dataIso(data).slice(5)
  // À noite, um banco em UTC já está no dia seguinte.
  const amanha = somarDias(hoje, 1)
  const fim = pontos.at(-1)?.data === chave(amanha) ? amanha : hoje
  return Array.from({ length: 7 }, (_, i) => {
    const dia = chave(somarDias(fim, i - 6))
    return {
      dia: dia.split('-').reverse().join('/'),
      total: pontos.find(({ data }) => data === dia)?.total ?? 0,
    }
  })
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

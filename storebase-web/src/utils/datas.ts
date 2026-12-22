import type { FaturamentoMes } from '../types'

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

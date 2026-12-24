import type { Recorte } from '../types/favorito'
import type { Periodo } from '../types'
import { dataIso, ultimosDias } from './datas'

export const RECORTES: { valor: Recorte; texto: string }[] = [
  { valor: 'HOJE', texto: 'Hoje' },
  { valor: 'ULTIMOS_7', texto: 'Últimos 7 dias' },
  { valor: 'ULTIMOS_30', texto: 'Últimos 30 dias' },
  { valor: 'ESTE_MES', texto: 'Este mês' },
  { valor: 'MES_PASSADO', texto: 'Mês passado' },
  { valor: 'ESTE_ANO', texto: 'Este ano' },
  { valor: 'ANO_PASSADO', texto: 'Ano passado' },
  { valor: 'FIXO', texto: 'Escolher as datas' },
]

/** As datas de um período que acompanha o calendário. */
export function periodoDe(recorte: Exclude<Recorte, 'FIXO'>, hoje = new Date()): Periodo {
  const ano = hoje.getFullYear()
  const mes = hoje.getMonth()
  const entre = (inicio: Date, fim: Date) => ({ dataInicio: dataIso(inicio), dataFim: dataIso(fim) })
  switch (recorte) {
    case 'HOJE':
      return entre(hoje, hoje)
    case 'ULTIMOS_7':
      return ultimosDias(7, hoje)
    case 'ULTIMOS_30':
      return ultimosDias(30, hoje)
    case 'ESTE_MES':
      return entre(new Date(ano, mes, 1), hoje)
    case 'MES_PASSADO':
      return entre(new Date(ano, mes - 1, 1), new Date(ano, mes, 0))
    case 'ESTE_ANO':
      return entre(new Date(ano, 0, 1), hoje)
    case 'ANO_PASSADO':
      return entre(new Date(ano - 1, 0, 1), new Date(ano - 1, 11, 31))
  }
}

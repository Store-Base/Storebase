import type { MetasDoMes, MetasEntrada, MinhaMeta } from '../types'
import { http } from './http'

/** O mês vai em AAAA-MM. */
export async function buscarMetas(mes: string): Promise<MetasDoMes> {
  return (await http.get<MetasDoMes>(`/metas/${mes}`)).data
}

export async function salvarMetas(mes: string, metas: MetasEntrada): Promise<void> {
  await http.put(`/metas/${mes}`, metas)
}

export async function buscarMinhaMeta(): Promise<MinhaMeta> {
  return (await http.get<MinhaMeta>('/metas/minha')).data
}

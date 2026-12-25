import { http } from './http'

export async function buscarLayouts(): Promise<Record<string, string>> {
  return (await http.get<Record<string, string>>('/layout-listas')).data
}

export async function gravarLayout(lista: string, colunas: string): Promise<void> {
  await http.put('/layout-listas', { lista, colunas })
}

export async function voltarAoPadrao(lista: string): Promise<void> {
  await http.delete('/layout-listas', { params: { lista } })
}

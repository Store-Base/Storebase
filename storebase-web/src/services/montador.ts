import type { Definicao, Fonte, RelatorioSalvo, Resultado } from '../types/montador'
import { http } from './http'

export async function listarFontes(): Promise<Fonte[]> {
  return (await http.get<Fonte[]>('/montador/fontes')).data
}

export async function executarRelatorio(definicao: Definicao): Promise<Resultado> {
  const pedido = {
    ...definicao,
    ordenar: definicao.ordenar || null,
    de: definicao.de || null,
    ate: definicao.ate || null,
  }
  return (await http.post<Resultado>('/montador/executar', pedido)).data
}

export async function listarSalvos(): Promise<RelatorioSalvo[]> {
  return (await http.get<RelatorioSalvo[]>('/montador/salvos')).data
}

export async function salvarRelatorio(
  id: number | null,
  nome: string,
  definicao: Definicao,
  compartilhado: boolean,
): Promise<void> {
  const corpo = { nome, definicao: JSON.stringify(definicao), compartilhado }
  if (id === null) await http.post('/montador/salvos', corpo)
  else await http.put(`/montador/salvos/${id}`, corpo)
}

export async function excluirRelatorio(id: number): Promise<void> {
  await http.delete(`/montador/salvos/${id}`)
}

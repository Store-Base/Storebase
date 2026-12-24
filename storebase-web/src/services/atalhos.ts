import type { AcaoAtalho, Atalho } from '../types'
import { http } from './http'

export async function listarAtalhos(): Promise<Atalho[]> {
  return (await http.get<Atalho[]>('/atalhos')).data
}

/** A ação que não vier volta ao padrão. */
export async function salvarAtalhos(teclas: Partial<Record<AcaoAtalho, string>>): Promise<Atalho[]> {
  return (await http.put<Atalho[]>('/atalhos', teclas)).data
}

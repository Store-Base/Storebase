import type { CodigoTela } from '../types'
import { http } from './http'

export interface PerfilAcesso {
  id: number
  nome: string
  telas: CodigoTela[]
}

export async function listarPerfis(): Promise<PerfilAcesso[]> {
  return (await http.get<PerfilAcesso[]>('/perfis-acesso')).data
}

/** Um nome que já existe troca as telas dele. */
export async function salvarPerfil(nome: string, telas: CodigoTela[]): Promise<PerfilAcesso[]> {
  return (await http.post<PerfilAcesso[]>('/perfis-acesso', { nome, telas })).data
}

export async function excluirPerfil(id: number): Promise<PerfilAcesso[]> {
  return (await http.delete<PerfilAcesso[]>(`/perfis-acesso/${id}`)).data
}

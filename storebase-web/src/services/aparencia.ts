import type { Aparencia } from '../types'
import { http } from './http'

export async function buscarAparencia(): Promise<Aparencia> {
  return (await http.get<Aparencia>('/aparencia')).data
}

export async function salvarAparencia(aparencia: Aparencia): Promise<Aparencia> {
  return (await http.put<Aparencia>('/aparencia', aparencia)).data
}

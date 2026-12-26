import type { EventoVenda, Recente, TipoRegistro } from '../types'
import { http } from './http'

export async function listarRecentes(): Promise<Recente[]> {
  return (await http.get<Recente[]>('/recentes', { erroNaTela: true })).data
}

export async function registrarRecente(tipo: TipoRegistro, id: number): Promise<void> {
  await http.post('/recentes', { tipo, id }, { erroNaTela: true })
}

export async function buscarHistorico(tipo: TipoRegistro, id: number): Promise<EventoVenda[]> {
  return (await http.get<EventoVenda[]>(`/historico/${tipo}/${id}`)).data
}

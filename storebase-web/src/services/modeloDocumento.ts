import type { ModeloDocumento, SituacaoModelo } from '../types'
import { http } from './http'

export async function buscarModeloDocumento(): Promise<SituacaoModelo> {
  return (await http.get<SituacaoModelo>('/modelo-documento')).data
}

export async function salvarModeloDocumento(modelo: ModeloDocumento): Promise<SituacaoModelo> {
  return (await http.put<SituacaoModelo>('/modelo-documento', modelo)).data
}

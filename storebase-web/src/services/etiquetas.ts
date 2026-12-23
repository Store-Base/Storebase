import type { ModeloEtiqueta, ModeloEtiquetaEntrada } from '../types'
import { http } from './http'

export async function listarModelosEtiqueta(): Promise<ModeloEtiqueta[]> {
  return (await http.get<ModeloEtiqueta[]>('/etiquetas/modelos')).data
}

export async function cadastrarModeloEtiqueta(modelo: ModeloEtiquetaEntrada): Promise<number> {
  return (await http.post<{ id: number }>('/etiquetas/modelos', modelo)).data.id
}

export async function atualizarModeloEtiqueta(id: number, modelo: ModeloEtiquetaEntrada) {
  await http.put(`/etiquetas/modelos/${id}`, modelo)
}

export async function excluirModeloEtiqueta(id: number): Promise<void> {
  await http.delete(`/etiquetas/modelos/${id}`)
}

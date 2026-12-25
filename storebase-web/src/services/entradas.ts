import type { EntradaNota, EntradaNotaPedido, NotaLida } from '../types'
import { http } from './http'

export async function listarEntradas(): Promise<EntradaNota[]> {
  return (await http.get<EntradaNota[]>('/entradas')).data
}

/** Só lê a nota e reconhece os produtos: nada é gravado. */
export async function lerXmlNota(arquivo: File): Promise<NotaLida> {
  const headers = { 'Content-Type': 'application/xml' }
  const nota = (await http.post<NotaLida>('/entradas/xml', arquivo, { headers })).data
  return { ...nota, xml: await arquivo.text() }
}

export async function registrarEntradaNota(nota: EntradaNotaPedido): Promise<{ id: number }> {
  return (await http.post<{ id: number }>('/entradas', nota)).data
}

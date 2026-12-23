import type { Fornecedor, FornecedorEntrada } from '../types'
import { http } from './http'

export async function listarFornecedores(): Promise<Fornecedor[]> {
  return (await http.get<Fornecedor[]>('/fornecedores')).data
}

export async function cadastrarFornecedor(fornecedor: FornecedorEntrada): Promise<void> {
  await http.post('/fornecedores', fornecedor)
}

export async function atualizarFornecedor(id: number, fornecedor: FornecedorEntrada): Promise<void> {
  await http.put(`/fornecedores/${id}`, fornecedor)
}

/** O servidor recusa se ele tem entradas ou pedidos. */
export async function excluirFornecedor(id: number): Promise<void> {
  await http.delete(`/fornecedores/${id}`)
}

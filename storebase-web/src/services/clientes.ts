import type { Cliente, ClienteEntrada, Venda } from '../types'
import { http } from './http'

export async function listarClientes(): Promise<Cliente[]> {
  return (await http.get<Cliente[]>('/clientes')).data
}

export async function buscarCliente(id: number): Promise<Cliente> {
  return (await http.get<Cliente>(`/clientes/${id}`)).data
}

export async function buscarClientesPorNome(nome: string): Promise<Cliente[]> {
  return (await http.get<Cliente[]>('/clientes/buscar', { params: { nome } })).data
}

export async function buscarClientePorCpf(cpf: string): Promise<Cliente> {
  return (await http.get<Cliente>(`/clientes/cpf/${encodeURIComponent(cpf)}`)).data
}

export async function listarHistoricoCliente(id: number): Promise<Venda[]> {
  return (await http.get<Venda[]>(`/clientes/${id}/historico`)).data
}

export async function cadastrarCliente(cliente: ClienteEntrada): Promise<void> {
  await http.post('/clientes', cliente)
}

export async function atualizarCliente(id: number, cliente: ClienteEntrada): Promise<void> {
  await http.put(`/clientes/${id}`, cliente)
}

export async function excluirCliente(id: number): Promise<void> {
  await http.delete(`/clientes/${id}`)
}

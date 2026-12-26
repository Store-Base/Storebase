import type { EnderecoExtra } from '../types/cliente'
import type {
  Cliente,
  ClienteEntrada,
  CreditoCliente,
  FiltroPagina,
  Pagina,
} from '../types'
import { limparDocumento } from '../utils/documento'
import { http } from './http'

export async function listarClientes(): Promise<Cliente[]> {
  return (await http.get<Cliente[]>('/clientes')).data
}

export async function listarPaginaClientes(filtro: FiltroPagina): Promise<Pagina<Cliente>> {
  return (await http.get<Pagina<Cliente>>('/clientes', { params: filtro })).data
}

export async function buscarCliente(id: number): Promise<Cliente> {
  return (await http.get<Cliente>(`/clientes/${id}`)).data
}

export async function buscarClientesPorNome(nome: string): Promise<Cliente[]> {
  return (await http.get<Cliente[]>('/clientes/buscar', { params: { nome } })).data
}

/** CPF ou CNPJ. Vai sem máscara: o servidor recusa a barra do CNPJ no endereço. */
export async function buscarClientePorCpf(documento: string): Promise<Cliente> {
  return (await http.get<Cliente>(`/clientes/cpf/${limparDocumento(documento)}`)).data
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

export async function consultarCredito(id: number): Promise<CreditoCliente> {
  return (await http.get<CreditoCliente>(`/clientes/${id}/credito`)).data
}

/** Valor positivo gera crédito; negativo retira. */
export async function lancarCredito(
  id: number,
  valor: number,
  observacao: string,
): Promise<CreditoCliente> {
  return (await http.post<CreditoCliente>(`/clientes/${id}/credito`, { valor, observacao })).data
}

/** Nulo tira o limite. */
export async function definirLimiteCredito(
  id: number,
  limite: number | null,
): Promise<CreditoCliente> {
  return (await http.put<CreditoCliente>(`/clientes/${id}/credito/limite`, { limite })).data
}

export const listarEnderecos = async (clienteId: number) =>
  (await http.get<EnderecoExtra[]>(`/clientes/${clienteId}/enderecos`)).data
export const salvarEndereco = async (clienteId: number, id: number | null, dados: Omit<EnderecoExtra, 'id'>) => {
  if (id === null) await http.post(`/clientes/${clienteId}/enderecos`, dados)
  else await http.put(`/clientes/${clienteId}/enderecos/${id}`, dados)
}
export const excluirEndereco = async (clienteId: number, id: number) => {
  await http.delete(`/clientes/${clienteId}/enderecos/${id}`)
}

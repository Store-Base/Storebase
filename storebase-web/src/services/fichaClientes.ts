import type { AnaliseClientes, FichaCliente, ParteCliente } from '../types'
import { http } from './http'

export async function buscarFicha(id: number): Promise<FichaCliente> {
  return (await http.get<FichaCliente>(`/clientes/${id}/ficha`)).data
}

export async function salvarObservacoes(id: number, observacoes: string): Promise<void> {
  await http.put(`/clientes/${id}/observacoes`, { observacoes })
}

export async function analisarClientes(): Promise<AnaliseClientes> {
  return (await http.get<AnaliseClientes>('/analise-clientes')).data
}

export async function juntarClientes(
  manterId: number,
  removerId: number,
  usarDoOutro: ParteCliente[],
): Promise<void> {
  await http.post('/analise-clientes/juntar', { manterId, removerId, usarDoOutro })
}

export async function marcarClientesDiferentes(um: number, outro: number): Promise<void> {
  await http.post('/analise-clientes/diferentes', { um, outro })
}

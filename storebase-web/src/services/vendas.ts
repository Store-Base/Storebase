import type {
  Comprovante,
  FiltroVendas,
  ListaVendas,
  RegistroCriado,
  Venda,
  VendaEntrada,
} from '../types'
import { http } from './http'

export async function listarVendas(filtro: FiltroVendas = {}): Promise<ListaVendas> {
  return (await http.get<ListaVendas>('/vendas', { params: filtro })).data
}

export async function buscarVenda(id: number): Promise<Venda> {
  return (await http.get<Venda>(`/vendas/${id}`)).data
}

export async function listarVendasDoCliente(clienteId: number): Promise<Venda[]> {
  return (await http.get<Venda[]>(`/vendas/cliente/${clienteId}`)).data
}

export async function registrarVenda(venda: VendaEntrada): Promise<RegistroCriado> {
  return (await http.post<RegistroCriado>('/vendas', venda)).data
}

export async function buscarComprovante(id: number): Promise<Comprovante> {
  return (await http.get<Comprovante>(`/vendas/${id}/comprovante`)).data
}

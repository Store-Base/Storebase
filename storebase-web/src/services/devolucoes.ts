import type { Devolucao, DevolucaoEntrada, VendaDisponivel } from '../types'
import { http } from './http'

export async function listarDevolucoes(): Promise<Devolucao[]> {
  return (await http.get<Devolucao[]>('/devolucoes')).data
}

export async function buscarVendaDisponivel(vendaId: number): Promise<VendaDisponivel> {
  return (await http.get<VendaDisponivel>(`/devolucoes/venda/${vendaId}`)).data
}

export async function registrarDevolucao(devolucao: DevolucaoEntrada): Promise<Devolucao> {
  return (await http.post<Devolucao>('/devolucoes', devolucao)).data
}

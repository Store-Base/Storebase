import type { AutorizacaoDada, ConfiguracaoAutorizacao, PedidoAutorizacao } from '../types'
import { http } from './http'

export async function buscarConfiguracaoAutorizacao(): Promise<ConfiguracaoAutorizacao> {
  return (await http.get<ConfiguracaoAutorizacao>('/autorizacoes/configuracao')).data
}

export async function salvarConfiguracaoAutorizacao(
  configuracao: ConfiguracaoAutorizacao,
): Promise<ConfiguracaoAutorizacao> {
  return (await http.put<ConfiguracaoAutorizacao>('/autorizacoes/configuracao', configuracao)).data
}

export async function pedirAutorizacao(
  pedido: PedidoAutorizacao & { login: string; senha: string; motivo: string },
): Promise<AutorizacaoDada> {
  return (await http.post<AutorizacaoDada>('/autorizacoes', pedido)).data
}

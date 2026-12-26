import type { AcessoTemporario, CodigoTela, MeuAcesso } from '../types'
import { http } from './http'

export async function listarAcessos(): Promise<AcessoTemporario[]> {
  return (await http.get<AcessoTemporario[]>('/acessos-temporarios')).data
}

export async function liberarAcesso(pedido: {
  funcionarioId: number
  tela: CodigoTela
  minutos: number
  motivo: string
}): Promise<void> {
  await http.post('/acessos-temporarios', pedido)
}

export async function encerrarAcesso(id: number): Promise<void> {
  await http.post(`/acessos-temporarios/${id}/encerrar`)
}

export async function meusAcessos(): Promise<MeuAcesso[]> {
  // A consulta roda sozinha: sem servidor, não enche a tela de avisos.
  return (await http.get<MeuAcesso[]>('/acessos-temporarios/meus', { erroNaTela: true })).data
}

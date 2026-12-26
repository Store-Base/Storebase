import type { ConfiguracaoNfse, ItemServico, NotaServico, OrdemSemNota, Servico } from '../types'
import { http } from './http'

export async function buscarConfiguracaoNfse(): Promise<ConfiguracaoNfse> {
  return (await http.get<ConfiguracaoNfse>('/nfse/configuracao')).data
}

export async function salvarConfiguracaoNfse(configuracao: ConfiguracaoNfse): Promise<void> {
  await http.put('/nfse/configuracao', configuracao)
}

export async function listarNfse(inicio: string, fim: string): Promise<NotaServico[]> {
  return (await http.get<NotaServico[]>('/nfse', { params: { inicio, fim } })).data
}

export async function ordensSemNfse(): Promise<OrdemSemNota[]> {
  return (await http.get<OrdemSemNota[]>('/nfse/pendentes')).data
}

export async function nfseDaOrdem(ordemId: number): Promise<NotaServico[]> {
  return (await http.get<NotaServico[]>(`/ordens-servico/${ordemId}/nfse`)).data
}

export async function emitirNfseDaOrdem(ordemId: number): Promise<NotaServico[]> {
  return (await http.post<NotaServico[]>(`/ordens-servico/${ordemId}/nfse`)).data
}

export async function emitirNfseManual(pedido: {
  clienteId: number
  servicos: ItemServico[]
  gerarConta: boolean
  vencimento: string | null
}): Promise<NotaServico[]> {
  return (await http.post<NotaServico[]>('/nfse/manual', pedido)).data
}

export async function cancelarNfse(id: number, texto: string): Promise<void> {
  await http.post(`/nfse/${id}/cancelar`, { texto })
}

export async function listarServicos(): Promise<Servico[]> {
  return (await http.get<Servico[]>('/servicos')).data
}

export async function salvarServico({ id, ...servico }: Omit<Servico, 'id'> & { id?: number }): Promise<void> {
  if (id) await http.put(`/servicos/${id}`, servico)
  else await http.post('/servicos', servico)
}

export async function excluirServico(id: number): Promise<void> {
  await http.delete(`/servicos/${id}`)
}

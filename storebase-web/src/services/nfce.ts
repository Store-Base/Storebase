import type { ConfiguracaoNfce, Nfce } from '../types'
import { http } from './http'

export async function buscarConfiguracaoNfce(): Promise<ConfiguracaoNfce> {
  return (await http.get<ConfiguracaoNfce>('/nfce/configuracao')).data
}

export async function salvarConfiguracaoNfce(configuracao: ConfiguracaoNfce): Promise<void> {
  await http.put('/nfce/configuracao', configuracao)
}

/** Nulo quando a venda não tem NFC-e: o servidor responde sem conteúdo. */
export async function buscarNfce(vendaId: number): Promise<Nfce | null> {
  return (await http.get<Nfce>(`/vendas/${vendaId}/nfce`)).data || null
}

export async function emitirNfce(vendaId: number): Promise<Nfce> {
  return (await http.post<Nfce>(`/vendas/${vendaId}/nfce`)).data
}

export async function baixarXmlNfce(vendaId: number): Promise<Blob> {
  return (await http.get<Blob>(`/vendas/${vendaId}/nfce/xml`, { responseType: 'blob' })).data
}

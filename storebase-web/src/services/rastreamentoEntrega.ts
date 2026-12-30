import type { EntradaRastreamento, LinkCriado, PainelRastreamento, PosicaoEntrega, RastreamentoPublico } from '../types/rastreamentoEntrega'
import { http } from './http'

const rota = '/frota/rastreamento'
export async function painelRastreamento(inicio: string, fim: string) {
  return (await http.get<PainelRastreamento>(rota, { params: { inicio, fim } })).data
}
export async function historicoRastreamento(id: number) {
  return (await http.get<PosicaoEntrega[]>(rota + '/' + id + '/posicoes')).data
}
export async function registrarPosicaoEntrega(id: number, e: EntradaRastreamento) {
  return (await http.post<PosicaoEntrega>(rota + '/' + id + '/posicoes', e)).data
}
export async function cancelarPosicaoEntrega(entrega: number, posicao: number, motivo: string) {
  return (await http.post<PosicaoEntrega>(rota + '/' + entrega + '/posicoes/' + posicao + '/cancelar', { motivo })).data
}
export async function gerarLinkEntrega(entrega: number, dias: number) {
  return (await http.post<LinkCriado>(rota + '/' + entrega + '/link', { dias })).data
}
export async function revogarLinkEntrega(entrega: number) {
  await http.delete(rota + '/' + entrega + '/link')
}

export type ResultadoPublico = { estado: 'ok'; dados: RastreamentoPublico } | { estado: 'indisponivel' | 'erro' }
/** Sem chave de sessão ou empresa; segredo no corpo e não no endereço da API. */
export async function consultarRastreamentoPublico(token: string): Promise<ResultadoPublico> {
  if (!/^[A-Za-z0-9_-]{43}$/.test(token)) return { estado: 'indisponivel' }
  try {
    const r = await fetch((import.meta.env.VITE_API_URL ?? '/api') + '/rastreamento-publico/consultar', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ token }),
      cache: 'no-store', credentials: 'omit', referrerPolicy: 'no-referrer',
    })
    if (r.status === 404) return { estado: 'indisponivel' }
    if (!r.ok) return { estado: 'erro' }
    return { estado: 'ok', dados: await r.json() as RastreamentoPublico }
  } catch { return { estado: 'erro' } }
}

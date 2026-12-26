import type { Preferencias } from '../types'
import { http } from './http'

/** Nulo quando a pessoa nunca gravou. */
export async function buscarPreferencias(): Promise<Preferencias | null> {
  const resposta = await http.get<Preferencias>('/preferencias', { erroNaTela: true })
  return resposta.status === 204 ? null : resposta.data
}

export async function salvarPreferencias(preferencias: Preferencias): Promise<void> {
  await http.put('/preferencias', preferencias, { erroNaTela: true })
}

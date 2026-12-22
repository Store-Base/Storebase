import type { Sessao } from '../types'

export const CHAVE_SESSAO = 'storebase.sessao'

export function lerSessao(): Sessao | null {
  try {
    const sessao = JSON.parse(localStorage.getItem(CHAVE_SESSAO) ?? 'null') as Sessao | null
    return sessao?.token && sessao.cargo ? sessao : null
  } catch {
    return null
  }
}

export function gravarSessao(sessao: Sessao): void {
  localStorage.setItem(CHAVE_SESSAO, JSON.stringify(sessao))
}

export function apagarSessao(): void {
  localStorage.removeItem(CHAVE_SESSAO)
}

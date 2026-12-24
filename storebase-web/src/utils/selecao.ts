import { lerSessao } from './sessao'

/** Empresa em que se está trabalhando. */
export interface SelecaoLocal {
  empresaId: number
}

export const SELECAO_PADRAO: SelecaoLocal = { empresaId: 1 }

/**
 * A escolha vale por aba: trocar em uma não muda para onde a outra grava. A aba nova começa com a última escolha
 * da pessoa neste computador.
 */
function chave(): string | null {
  const sessao = lerSessao()
  return sessao ? `storebase.local.${sessao.id}` : null
}

/** Nula quando ninguém escolheu: o servidor usa a primeira empresa da pessoa. */
export function lerSelecao(): SelecaoLocal | null {
  const nome = chave()
  if (!nome) return null
  let gravada = sessionStorage.getItem(nome)
  if (gravada === null) {
    gravada = localStorage.getItem(nome) ?? 'null'
    sessionStorage.setItem(nome, gravada)
  }
  try {
    return JSON.parse(gravada) as SelecaoLocal | null
  } catch {
    return null
  }
}

export function gravarSelecao(selecao: SelecaoLocal): void {
  const nome = chave()
  if (!nome) return
  sessionStorage.setItem(nome, JSON.stringify(selecao))
  localStorage.setItem(nome, JSON.stringify(selecao))
}

/** Empresa que um relatório está consultando, sem trocar a empresa de trabalho. */
let consultada: SelecaoLocal | undefined

export function consultarOutraEmpresa(selecao?: SelecaoLocal): void {
  consultada = selecao
}

export function empresaConsultada(): SelecaoLocal | undefined {
  return consultada
}

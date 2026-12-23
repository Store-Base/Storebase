import type { AvisoEstoqueEntrada, SituacaoAvisoEstoque } from '../types'
import { http } from './http'

const ROTA = '/configuracoes/aviso-estoque'

export async function buscarAvisoEstoque(): Promise<SituacaoAvisoEstoque> {
  return (await http.get<SituacaoAvisoEstoque>(ROTA)).data
}

export async function salvarAvisoEstoque(aviso: AvisoEstoqueEntrada): Promise<void> {
  await http.put(ROTA, aviso)
}

/** Vai para os e-mails já salvos. */
export async function testarAvisoEstoque(): Promise<void> {
  await http.post(`${ROTA}/testar`, undefined, { timeout: 45_000 })
}

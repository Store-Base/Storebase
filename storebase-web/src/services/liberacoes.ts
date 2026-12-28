import type {
  AlertaConduta,
  AvisosLiberacao,
  ExcecaoInadimplencia,
  Liberacao,
  LimiteFuncionario,
  Pagina,
  RegrasAprovacao,
  RegrasBloqueio,
  SituacaoLiberacao,
} from '../types'
import { http } from './http'

export async function listarLiberacoes(
  situacao: SituacaoLiberacao | '',
  page: number,
): Promise<Pagina<Liberacao>> {
  const params = { situacao: situacao || undefined, page, size: 10 }
  return (await http.get<Pagina<Liberacao>>('/liberacoes', { params })).data
}

export async function decidirLiberacao(id: number, aprovar: boolean, resposta?: string): Promise<void> {
  await http.post(`/liberacoes/${id}/decidir`, { aprovar, resposta })
}

export async function pedirLiberacao(id: number, motivo: string): Promise<void> {
  await http.post(`/liberacoes/${id}/pedir`, { motivo })
}

export async function confirmarLiberacao(id: number, motivo: string): Promise<void> {
  await http.post(`/liberacoes/${id}/confirmar`, { motivo })
}

export async function liberarComSenha(
  id: number,
  dados: { login: string; senha: string; motivo: string },
): Promise<void> {
  await http.post(`/liberacoes/${id}/liberar`, dados)
}

export async function consultarAvisosLiberacao(): Promise<AvisosLiberacao> {
  // A consulta roda sozinha: sem servidor, não enche a tela de avisos.
  return (await http.get<AvisosLiberacao>('/liberacoes/avisos', { erroNaTela: true })).data
}

export async function listarAlertas(): Promise<AlertaConduta[]> {
  return (await http.get<AlertaConduta[]>('/liberacoes/alertas')).data
}

export async function buscarRegras(): Promise<RegrasBloqueio> {
  return (await http.get<RegrasBloqueio>('/liberacoes/regras')).data
}

export async function salvarRegras(regras: RegrasBloqueio): Promise<RegrasBloqueio> {
  return (await http.put<RegrasBloqueio>('/liberacoes/regras', regras)).data
}

export async function listarLimites(): Promise<LimiteFuncionario[]> {
  return (await http.get<LimiteFuncionario[]>('/liberacoes/limites')).data
}

/** Sem nenhum valor, a pessoa volta a seguir o limite geral. */
export async function salvarLimite(limite: LimiteFuncionario): Promise<void> {
  await http.put('/liberacoes/limites', limite)
}

export async function listarExcecoes(): Promise<ExcecaoInadimplencia[]> {
  return (await http.get<ExcecaoInadimplencia[]>('/liberacoes/excecoes')).data
}

export async function salvarExcecao(clienteId: number, motivo: string): Promise<void> {
  await http.put(`/liberacoes/excecoes/${clienteId}`, { motivo })
}

export async function excluirExcecao(clienteId: number): Promise<void> {
  await http.delete(`/liberacoes/excecoes/${clienteId}`)
}

export async function buscarAprovacaoDeContas(): Promise<RegrasAprovacao> {
  return (await http.get<RegrasAprovacao>('/liberacoes/contas')).data
}

export async function salvarRegraDeAprovacao(regra: RegrasAprovacao['geral']): Promise<void> {
  await http.put('/liberacoes/contas/regra', regra)
}

/** Sem limite, a pessoa volta a seguir o da empresa. */
export async function salvarLimiteDeAprovacao(funcionarioId: number, limite: number | null): Promise<void> {
  await http.put('/liberacoes/contas/limite', { funcionarioId, limite })
}

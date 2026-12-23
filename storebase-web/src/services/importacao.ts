import type { LinhaPlanilha } from '../utils/importacao'
import { http } from './http'

export interface ResultadoLinha {
  linha: number
  referencia: string
  nome: string
  situacao: 'NOVO' | 'ATUALIZAR' | 'IGNORADO' | 'ERRO'
  mensagem: string | null
}

export async function simularImportacao(
  linhas: LinhaPlanilha[],
  atualizarExistentes: boolean,
): Promise<ResultadoLinha[]> {
  const corpo = { linhas, atualizarExistentes }
  return (await http.post<ResultadoLinha[]>('/importacao-produtos/previa', corpo)).data
}

export async function importarProdutos(
  linhas: LinhaPlanilha[],
  atualizarExistentes: boolean,
): Promise<ResultadoLinha[]> {
  const corpo = { linhas, atualizarExistentes }
  return (await http.post<ResultadoLinha[]>('/importacao-produtos', corpo)).data
}

import type { ConfiguracaoBackup, SituacaoBackup } from '../types'
import { http } from './http'

export async function buscarBackup(): Promise<SituacaoBackup> {
  return (await http.get<SituacaoBackup>('/backup')).data
}

export async function salvarBackup(configuracao: ConfiguracaoBackup): Promise<SituacaoBackup> {
  return (await http.put<SituacaoBackup>('/backup', configuracao)).data
}

export async function fazerBackup(): Promise<SituacaoBackup> {
  return (await http.post<SituacaoBackup>('/backup/executar')).data
}

export async function salvarCopiaBackup(copia: { pasta: string; senha: string; removerSenha: boolean }): Promise<SituacaoBackup> {
  return (await http.put<SituacaoBackup>('/backup/copia', copia)).data
}

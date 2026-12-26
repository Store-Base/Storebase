import type { MudancaConfiguracao } from '../types'
import { http } from './http'

export async function listarMudancas(): Promise<MudancaConfiguracao[]> {
  return (await http.get<MudancaConfiguracao[]>('/historico-configuracoes')).data
}

export async function voltarMudanca(id: number, motivo: string): Promise<void> {
  await http.post(`/historico-configuracoes/${id}/voltar`, { motivo })
}

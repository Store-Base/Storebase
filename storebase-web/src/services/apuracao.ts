import type { ApuracaoMes, ImpostoApurado } from '../types/apuracao'
import { http } from './http'

/** O mês vem como AAAA-MM. */
export async function apurarMes(mes: string): Promise<ApuracaoMes> {
  return (await http.get<ApuracaoMes>('/apuracao', { params: { mes: `${mes}-01` } })).data
}

export async function incluirAjusteApuracao(ajuste: {
  mes: string
  imposto: ImpostoApurado
  credito: boolean
  valor: number
  descricao: string
}): Promise<void> {
  const { mes, ...resto } = ajuste
  await http.post('/apuracao/ajustes', { ...resto, competencia: `${mes}-01` })
}

export async function excluirAjusteApuracao(id: number): Promise<void> {
  await http.delete(`/apuracao/ajustes/${id}`)
}

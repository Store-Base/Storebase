import type { Periodo } from '../types'
import type { AnalisePerdas, ConfiguracaoPerdas, MotivoPerda, Perda } from '../types/perdas'
import { http } from './http'

const datas = ({ dataInicio, dataFim }: Periodo) => ({ params: { inicio: dataInicio, fim: dataFim } })

export async function listarPerdas(periodo: Periodo): Promise<Perda[]> {
  return (await http.get<Perda[]>('/perdas', datas(periodo))).data
}

export async function analisarPerdas(periodo: Periodo): Promise<AnalisePerdas> {
  return (await http.get<AnalisePerdas>('/perdas/analise', datas(periodo))).data
}

export async function registrarPerda(pedido: {
  produtoId: number
  quantidade: number
  motivoId: number
  observacao: string
  foto: string | null
  autorizacaoId?: number
}): Promise<void> {
  await http.post('/perdas', pedido)
}

export async function estornarPerda(id: number, motivo: string, autorizacaoId?: number): Promise<void> {
  await http.post(`/perdas/${id}/estorno`, { motivo, autorizacaoId })
}

export async function buscarFotoPerda(id: number): Promise<string> {
  return (await http.get<{ foto: string }>(`/perdas/${id}/foto`)).data.foto
}

export async function listarMotivosPerda(): Promise<MotivoPerda[]> {
  return (await http.get<MotivoPerda[]>('/perdas/motivos')).data
}

export async function incluirMotivoPerda(nome: string): Promise<void> {
  await http.post('/perdas/motivos', { nome })
}

export async function atualizarMotivoPerda(motivo: MotivoPerda): Promise<void> {
  await http.put(`/perdas/motivos/${motivo.id}`, motivo)
}

export async function buscarConfiguracaoPerdas(): Promise<ConfiguracaoPerdas> {
  return (await http.get<ConfiguracaoPerdas>('/perdas/configuracao')).data
}

export async function salvarConfiguracaoPerdas(configuracao: ConfiguracaoPerdas): Promise<void> {
  await http.put('/perdas/configuracao', configuracao)
}

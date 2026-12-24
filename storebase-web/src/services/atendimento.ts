import type {
  Achado,
  Alerta,
  ConfiguracaoAtendimento,
  Envio,
  NotaAjuda,
  TipoEnvio,
} from '../types'
import { http } from './http'

export async function listarAlertas(): Promise<Alerta[]> {
  return (await http.get<Alerta[]>('/alertas')).data
}

export async function buscarGeral(q: string): Promise<Achado[]> {
  return (await http.get<Achado[]>('/busca', { params: { q } })).data
}

export async function buscarAtendimento(): Promise<{
  configuracao: ConfiguracaoAtendimento
  emailConfigurado: boolean
}> {
  return (await http.get('/atendimento/configuracao')).data
}

export async function salvarAtendimento(configuracao: ConfiguracaoAtendimento): Promise<void> {
  await http.put('/atendimento/configuracao', configuracao)
}

export async function listarNotasAjuda(): Promise<NotaAjuda[]> {
  return (await http.get<NotaAjuda[]>('/ajuda/notas')).data
}

/** Texto vazio apaga a nota. */
export async function salvarNotaAjuda(nota: NotaAjuda): Promise<void> {
  await http.put('/ajuda/notas', nota)
}

export async function listarEnvios(tipo: TipoEnvio, id: number): Promise<Envio[]> {
  return (await http.get<Envio[]>(`/envios/${tipo}/${id}`)).data
}

export async function enviarPorEmail(
  tipo: TipoEnvio,
  id: number,
  email: { destino: string; mensagem: string; arquivo: string },
): Promise<void> {
  await http.post(`/envios/${tipo}/${id}`, email)
}

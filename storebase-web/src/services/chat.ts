import type { ConversaChat, NaoLidasChat, PaginaChat } from '../types'
import { http } from './http'

/** As consultas que se repetem sozinhas não abrem aviso de erro a cada vez. */
const EM_SILENCIO = { erroNaTela: true }

export async function listarConversas(): Promise<ConversaChat[]> {
  return (await http.get<ConversaChat[]>('/chat/conversas', EM_SILENCIO)).data
}

export async function buscarMensagens(outro: number, antesDe?: number): Promise<PaginaChat> {
  return (
    await http.get<PaginaChat>(`/chat/conversas/${outro}`, {
      ...EM_SILENCIO,
      params: { antesDe },
    })
  ).data
}

export async function enviarMensagem(outro: number, texto: string): Promise<void> {
  await http.post(`/chat/conversas/${outro}`, { texto })
}

export async function marcarLidas(outro: number, ate: number): Promise<void> {
  await http.post(`/chat/conversas/${outro}/lidas`, null, { ...EM_SILENCIO, params: { ate } })
}

export async function buscarNaoLidas(): Promise<NaoLidasChat> {
  return (await http.get<NaoLidasChat>('/chat/nao-lidas', EM_SILENCIO)).data
}

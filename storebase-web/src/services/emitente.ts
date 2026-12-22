import type { Emitente, EmitenteEntrada } from '../types'
import { FalhaApi, http } from './http'

/** Nulo enquanto a loja não foi cadastrada. */
export async function buscarEmitente(): Promise<Emitente | null> {
  try {
    return (await http.get<Emitente>('/emitente', { semAviso404: true })).data
  } catch (erro) {
    if (erro instanceof FalhaApi && erro.status === 404) return null
    throw erro
  }
}

export async function salvarEmitente(emitente: EmitenteEntrada): Promise<void> {
  await http.put('/emitente', emitente)
}

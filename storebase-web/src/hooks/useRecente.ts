import { useEffect } from 'react'
import { registrarRecente } from '../services/recentes'
import type { TipoRegistro } from '../types'

/** Anota em "abertos por último" o registro que está na tela. Sem id, não faz nada. */
export function useRecente(tipo: TipoRegistro, id: number | null | undefined) {
  useEffect(() => {
    // É um atalho para depois: se falhar, a pessoa não precisa saber.
    if (id) registrarRecente(tipo, id).catch(() => {})
  }, [tipo, id])
}

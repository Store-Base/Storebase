import { createContext } from 'react'
import type { AcaoAtalho, Atalho } from '../types'

export const AtalhosContext = createContext<{
  tecla: (acao: AcaoAtalho) => string
  /** Depois de salvar na central, para valer sem recarregar a página. */
  atualizar: (atalhos: Atalho[]) => void
}>({ tecla: () => '', atualizar: () => {} })

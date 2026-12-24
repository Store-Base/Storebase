import { type ReactNode, useEffect, useMemo, useState } from 'react'
import { listarAtalhos } from '../services/atalhos'
import type { Atalho } from '../types'
import { ACOES_ATALHO } from '../utils/atalhos'
import { AtalhosContext } from './AtalhosContext'

/** As teclas da empresa. Até chegarem, ou se falhar, valem as de fábrica. */
export function AtalhosProvider({ children }: { children: ReactNode }) {
  const [atalhos, setAtalhos] = useState<Atalho[]>([])

  useEffect(() => {
    listarAtalhos().then(setAtalhos, () => {})
  }, [])

  const valor = useMemo(
    () => ({
      tecla: (acao: Atalho['acao']) =>
        atalhos.find((atalho) => atalho.acao === acao)?.tecla ??
        ACOES_ATALHO.find((item) => item.acao === acao)!.padrao,
      atualizar: setAtalhos,
    }),
    [atalhos],
  )

  return <AtalhosContext value={valor}>{children}</AtalhosContext>
}

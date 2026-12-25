import { type ReactNode, useCallback, useEffect, useMemo, useState } from 'react'
import { buscarLayouts, gravarLayout, voltarAoPadrao } from '../services/layoutListas'
import { type ColunaGuardada, lerLayout } from '../utils/layoutLista'
import { LayoutListasContext } from './LayoutListasContext'

export function LayoutListasProvider({ children }: { children: ReactNode }) {
  const [layouts, setLayouts] = useState<Record<string, ColunaGuardada[]>>({})

  useEffect(() => {
    let atual = true
    buscarLayouts().then(
      (guardados) => {
        if (atual) {
          setLayouts(Object.fromEntries(Object.entries(guardados).map(([lista, texto]) => [lista, lerLayout(texto)])))
        }
      },
      // Sem eles, as listas ficam no padrão.
      () => {},
    )
    return () => {
      atual = false
    }
  }, [])

  const guardar = useCallback(async (lista: string, colunas: ColunaGuardada[] | null) => {
    if (colunas) await gravarLayout(lista, JSON.stringify(colunas))
    else await voltarAoPadrao(lista)
    setLayouts((atuais) => ({ ...atuais, [lista]: colunas ?? [] }))
  }, [])

  const valor = useMemo(() => ({ layouts, guardar }), [layouts, guardar])
  return <LayoutListasContext value={valor}>{children}</LayoutListasContext>
}

import type { ReactNode } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { buscarAparencia } from '../services/aparencia'
import { cssDaCor } from '../utils/aparencia'
import { AparenciaContext } from './AparenciaContext'

const PADRAO = { cor: null, logo: null }

/** A cor e o logo da empresa em que se está. Até chegarem, o padrão. */
export function AparenciaProvider({ children }: { children: ReactNode }) {
  const aparencia = useConsulta(buscarAparencia).dados ?? PADRAO
  const css = cssDaCor(aparencia.cor)
  return (
    <AparenciaContext value={aparencia}>
      {css && <style>{css}</style>}
      {children}
    </AparenciaContext>
  )
}

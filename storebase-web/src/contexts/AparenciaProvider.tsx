import type { ReactNode } from 'react'
import { useConsulta } from '../hooks/useConsulta'
import { useTema } from '../hooks/useTema'
import { buscarAparencia } from '../services/aparencia'
import { cssDaCor } from '../utils/aparencia'
import { cssDaPaleta } from '../utils/paletas'
import { AparenciaContext } from './AparenciaContext'

const PADRAO = { cor: null, logo: null, tema: null }

/** As cores e o logo da empresa em que se está. Até chegarem, o padrão. */
export function AparenciaProvider({ children }: { children: ReactNode }) {
  const aparencia = useConsulta(buscarAparencia).dados ?? PADRAO
  const { paleta } = useTema()
  // A escolha da pessoa vale sobre a da empresa; a cor própria da empresa, sobre o tema dela.
  const css = paleta
    ? cssDaPaleta(paleta)
    : (cssDaCor(aparencia.cor) ?? cssDaPaleta(aparencia.tema))
  return (
    <AparenciaContext value={aparencia}>
      {css && <style>{css}</style>}
      {children}
    </AparenciaContext>
  )
}

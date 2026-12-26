import { createContext } from 'react'
import type { Aparencia } from '../types'

export const AparenciaContext = createContext<Aparencia>({ cor: null, logo: null, tema: null })

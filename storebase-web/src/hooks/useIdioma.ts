import { createContext, use } from 'react'
import { TemaContext } from '../contexts/TemaContext'
import { AVISO_FISCAL_PORTUGUES, type Idioma } from '../utils/idioma'
import { traduzirTelaTexto, traduzirTexto } from '../utils/traducoes'

/** Verdadeiro quando o trecho atual é fiscal e deve permanecer em português. */
export const AreaFiscalContext = createContext(false)

export function useIdioma() {
  const contexto = use(TemaContext)
  const ehFiscal = use(AreaFiscalContext)
  const idioma: Idioma = contexto?.idioma ?? 'pt-BR'

  return {
    idioma,
    mudarIdioma: contexto?.mudarIdioma ?? (() => {}),
    ehFiscal,
    avisoFiscal: AVISO_FISCAL_PORTUGUES[idioma],
    t: (texto: string) => traduzirTexto(texto, idioma, ehFiscal),
    tForaFiscal: (texto: string) => traduzirTexto(texto, idioma, false),
    tTela: (caminho: string, texto: string) => traduzirTelaTexto(caminho, texto, idioma),
  }
}

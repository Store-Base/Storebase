/** Idiomas da interface escolhidos por cada funcionário (N9). */
export type Idioma = 'pt-BR' | 'en' | 'es'

export interface OpcaoIdioma {
  valor: Idioma
  texto: string
  sigla: string
}

export const IDIOMAS: OpcaoIdioma[] = [
  { valor: 'pt-BR', texto: 'Português (Brasil)', sigla: 'PT' },
  { valor: 'en', texto: 'English', sigla: 'EN' },
  { valor: 'es', texto: 'Español', sigla: 'ES' },
]

const CHAVE_IDIOMA = 'storebase.idioma'

export function lerIdioma(): Idioma {
  const salvo = localStorage.getItem(CHAVE_IDIOMA)
  return salvo === 'en' || salvo === 'es' ? salvo : 'pt-BR'
}

export function gravarIdioma(idioma: Idioma): void {
  localStorage.setItem(CHAVE_IDIOMA, idioma)
}

export function normalizarIdioma(valor?: string | null): Idioma {
  return valor === 'en' || valor === 'es' ? valor : 'pt-BR'
}

/**
 * Rotas fiscais que permanecem em português por seguirem a legislação tributária brasileira
 * (NF-e, NFC-e, NFS-e, SPED, DIFAL, apuração, retenções, simuladores fiscais e matriz tributária).
 */
const PREFIXOS_FISCAIS = ['/fiscal/', '/notas', '/matriz-tributaria']

export function ehRotaFiscal(pathname: string): boolean {
  return PREFIXOS_FISCAIS.some((prefixo) => pathname === prefixo || pathname.startsWith(prefixo))
}

export const AVISO_FISCAL_PORTUGUES: Record<Idioma, string> = {
  'pt-BR': 'Telas e documentos fiscais permanecem em português conforme a legislação brasileira.',
  en: 'Tax and fiscal screens and documents remain in Portuguese in accordance with Brazilian tax legislation.',
  es: 'Las pantallas y documentos fiscales permanecen en portugués conforme a la legislación tributaria brasileña.',
}

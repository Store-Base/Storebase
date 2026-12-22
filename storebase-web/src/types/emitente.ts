/** IBS e CBS pelo regime regular ou recolhidos dentro do Simples Nacional. */
export type RegimeIbsCbs = 'REGULAR' | 'SIMPLES'

/** Dados fiscais da loja. */
export interface Emitente {
  razaoSocial: string
  /** 14 caracteres, sem máscara. */
  cnpj: string
  uf: string
  codigoIbge: string
  /** Campo CRT da NF-e, de 1 a 4. */
  crt: number
  regimeIbsCbs: RegimeIbsCbs
}

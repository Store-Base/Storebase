/** IBS e CBS pelo regime regular ou recolhidos dentro do Simples Nacional. */
export type RegimeIbsCbs = 'REGULAR' | 'SIMPLES'

/** Os regimes das empresas no Brasil. Os três lucros usam o mesmo CRT na nota. */
export type RegimeTributario =
  | 'MEI'
  | 'SIMPLES_NACIONAL'
  | 'SIMPLES_EXCESSO_SUBLIMITE'
  | 'LUCRO_PRESUMIDO'
  | 'LUCRO_REAL'
  | 'LUCRO_ARBITRADO'

/** Dados fiscais da loja. */
export interface Emitente {
  razaoSocial: string
  /** 14 caracteres, sem máscara. */
  cnpj: string
  uf: string
  codigoIbge: string
  /** Campo CRT da NF-e, de 1 a 4. O servidor tira do regime tributário. */
  crt: number
  /** Nulo na loja cadastrada antes da v2.3 com o CRT 3, que não diz qual é o lucro. */
  regimeTributario: RegimeTributario | null
  regimeIbsCbs: RegimeIbsCbs
}

export type EmitenteEntrada = Omit<Emitente, 'crt'>

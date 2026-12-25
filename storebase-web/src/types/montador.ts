export type TipoColuna = 'TEXTO' | 'NUMERO' | 'DINHEIRO' | 'DATA'

export interface ColunaMontador {
  chave: string
  titulo: string
  tipo: TipoColuna
}

export interface Fonte {
  chave: string
  titulo: string
  /** Nome da data que o período filtra. Nulo, a fonte não tem período. */
  periodo: string | null
  colunas: ColunaMontador[]
}

export interface Filtro {
  coluna: string
  operador: string
  valor: string
  ate: string
}

export interface Total {
  coluna: string
  funcao: string
}

export interface Definicao {
  fonte: string
  colunas: string[]
  filtros: Filtro[]
  agrupar: string[]
  totais: Total[]
  ordenar: string
  decrescente: boolean
  de: string
  ate: string
}

export interface Resultado {
  colunas: ColunaMontador[]
  linhas: (string | number | boolean | null)[][]
  resumo: (number | null)[]
  cortado: boolean
}

export interface RelatorioSalvo {
  id: number
  nome: string
  definicao: string
  compartilhado: boolean
  meu: boolean
  dono: string
}

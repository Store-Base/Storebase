export interface TaxaCartao {
  modalidade: 'DEBITO' | 'CREDITO'
  /** Nula vale para todas. */
  bandeira: string | null
  parcelasAte: number
  taxa: number
  prazoDias: number
  antecipado: boolean
}

export interface OperadoraTaxas {
  id: number
  nome: string
  padrao: boolean
  taxas: TaxaCartao[]
}

export interface Horario {
  /** De 1 (segunda) a 7 (domingo). */
  dias: string
  inicio: string
  fim: string
  preco: number
}

export interface Ficha {
  descricao: string
  especificacoes: string
}

export interface LucroVenda {
  lucro: number
  semCusto: number
  itens: { produtoId: number; nome: string; lucro: number | null }[]
}

export interface Repetido {
  id: number
  nome: string
  codigo: string
  precoVenda: number
  quantidadeEstoque: number
}

export type ClasseCurva = 'A' | 'B' | 'C' | 'D' | 'NOVO'

export interface ClasseProduto {
  produtoId: number
  classe: ClasseCurva
  classeLucro: 'A' | 'B' | 'C' | null
  anterior: ClasseCurva | null
  mudouEm: string | null
}

export interface Curva {
  configuracao: { dias: number; cruzada: boolean }
  produtos: ClasseProduto[]
}

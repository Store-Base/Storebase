/** Corpo de todo erro devolvido pela API. */
export interface ErroApi {
  message: string
}

/** Resposta paginada. A API ainda não devolve este formato: ele chega com o T16 (v1.5). */
export interface Pagina<T> {
  content: T[]
  totalElements: number
  totalPages: number
  currentPage: number
  size: number
}

export type SituacaoEstoque = 'OK' | 'BAIXO' | 'CRITICO'

export type FormaPagamento =
  | 'PIX'
  | 'DINHEIRO'
  | 'CARTAO_CREDITO'
  | 'CARTAO_DEBITO'
  | 'BOLETO'

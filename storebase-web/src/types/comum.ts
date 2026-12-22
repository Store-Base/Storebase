/** Corpo de todo erro devolvido pela API. */
export interface ErroApi {
  message: string
}

/** Resposta das listagens quando o parâmetro page é enviado. */
export interface Pagina<T> {
  content: T[]
  totalElements: number
  totalPages: number
  currentPage: number
  size: number
}

export interface FiltroPagina {
  /** Começa em zero. */
  page: number
  search?: string
  size?: number
}

export type SituacaoEstoque = 'OK' | 'BAIXO' | 'CRITICO'

export type FormaPagamento =
  | 'PIX'
  | 'DINHEIRO'
  | 'CARTAO_CREDITO'
  | 'CARTAO_DEBITO'
  | 'BOLETO'

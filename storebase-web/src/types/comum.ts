/** Corpo de todo erro devolvido pela API. */
export interface ErroApi {
  message: string
  /** A ação foi barrada e pode ser liberada. */
  bloqueio?: import('./liberacao').Bloqueio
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
  /** Só na lista de clientes. */
  perfil?: string
  /** Só na lista de produtos: a classe da curva ABC. */
  curva?: string
}

export type SituacaoEstoque = 'OK' | 'BAIXO' | 'CRITICO'

/** Forma de pagamento do cadastro. A venda e o orçamento guardam só o código. */
export interface FormaPagamento {
  codigo: string
  nome: string
  /** De 1 a 12. Com 1, só à vista. */
  maximoParcelas: number
  ativo: boolean
  /** A venda gera conta a receber, e o dinheiro entra na baixa. */
  aPrazo: boolean
  /** Dias até a primeira parcela, e entre uma e outra. */
  diasPrazo: number
}

/** O código não muda depois do cadastro. */
export type FormaPagamentoEntrada = Partial<Omit<FormaPagamento, 'codigo'>>

export interface ConfiguracaoVenda {
  /** Falso: o desconto é no total da venda. */
  descontoPorItem: boolean
  /** A loja abre e fecha o caixa, e as telas dele aparecem. */
  regimeCaixa: boolean
  /** Dá para mandar estoque desta empresa para outra. */
  transferenciaEmpresas: boolean
}

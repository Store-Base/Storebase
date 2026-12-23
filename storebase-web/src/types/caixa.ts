export type TipoMovimentoCaixa = 'VENDA' | 'CANCELAMENTO' | 'DEVOLUCAO' | 'REFORCO' | 'RETIRADA' | 'RECEBIMENTO' | 'PAGAMENTO'

/** Vendas e devoluções de uma forma de pagamento, sem reforço e retirada. */
export interface FormaDoCaixa {
  forma: string
  vendas: number
  devolucoes: number
  /** Baixas de contas a receber e a pagar. */
  recebimentos: number
  pagamentos: number
  total: number
}

export interface MovimentoCaixa {
  id: number
  /** Data e hora ISO, sem fuso. */
  data: string
  tipo: TipoMovimentoCaixa
  formaPagamento: string
  /** Positivo quando entra e negativo quando sai. */
  valor: number
  vendaId: number | null
  devolucaoId: number | null
  funcionario: string
  motivo: string | null
}

/** Só o dinheiro entra na contagem. As outras formas aparecem para conferir. */
export interface Caixa {
  id: number
  abertoEm: string
  abertoPor: string
  valorAbertura: number
  fechadoEm: string | null
  fechadoPor: string | null
  /** Dinheiro que deveria estar na gaveta. Com o caixa aberto, o de agora. */
  valorEsperado: number
  valorContado: number | null
  observacao: string | null
  vendasDinheiro: number
  reforcos: number
  retiradas: number
  devolucoes: number
  recebimentos: number
  pagamentos: number
  formas: FormaDoCaixa[]
  /** Nulos nas listas. */
  movimentos: MovimentoCaixa[] | null
  /** Negativa quando faltou dinheiro. Nula com o caixa aberto. */
  diferenca: number | null
}

export interface RelatorioCaixa {
  /** Os caixas abertos no período. */
  caixas: Caixa[]
  totais: {
    vendasDinheiro: number
    reforcos: number
    retiradas: number
    devolucoes: number
    recebimentos: number
    pagamentos: number
    /** Só dos caixas já fechados. */
    diferenca: number
    formas: FormaDoCaixa[]
  }
}

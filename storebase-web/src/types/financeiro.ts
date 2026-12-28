/** Uma parcela que o cliente deve. */
export interface ContaReceber {
  id: number
  clienteId: number
  cliente: string
  documento: string
  /** Nulo no débito lançado à mão. */
  vendaId: number | null
  faturaId: number | null
  descricao: string
  parcela: number
  parcelas: number
  valor: number
  valorPago: number
  saldo: number
  emissao: string
  /** O da fatura, quando a conta está numa. */
  vencimento: string
  cancelada: boolean
}

/** Uma parcela que a loja deve. */
export interface ContaPagar {
  id: number
  fornecedorId: number | null
  fornecedor: string | null
  entradaId: number | null
  descricao: string
  parcela: number
  parcelas: number
  valor: number
  valorPago: number
  saldo: number
  emissao: string
  vencimento: string
  cancelada: boolean
  /** Nulo quando a conta não precisou de aprovação. */
  aprovacao: 'PENDENTE' | 'APROVADA' | 'NEGADA' | null
}

export interface Baixa {
  id: number
  contaId: number
  data: string
  /** Quanto abateu da conta. */
  valor: number
  juros: number
  desconto: number
  formaPagamento: string
  funcionario: string
  estornada: boolean
  /** Feita pela venda paga na hora: só se desfaz pela própria venda. */
  automatica: boolean
}

export interface BaixaEntrada {
  formaPagamento: string
  /** Sem ela, vale a conta da forma de pagamento. */
  contaBancariaId?: number | null
  /** Só no pagamento fora do dinheiro: "AAAA-MM-DD" quando não foi hoje. */
  data?: string
  /** Sem valor, paga o saldo. */
  itens: { contaId: number; valor?: number; juros?: number; desconto?: number }[]
}

/** Débito do cliente ou conta da loja lançada à mão, à vista ou parcelada. */
export interface LancamentoEntrada {
  descricao: string
  valor: number
  parcelas: number
  primeiroVencimento: string
  intervaloDias: number
  planoContaId?: number | null
  /** "AAAA-MM"; sem ele, o mês padrão. */
  competencia?: string | null
}

export interface Fatura {
  id: number
  clienteId: number
  cliente: string
  documento: string
  emissao: string
  vencimento: string
  observacao: string | null
  cancelada: boolean
  contas: ContaReceber[]
  valor: number
  saldo: number
}

export interface ParcelaAPagar {
  vencimento: string
  valor: number
}

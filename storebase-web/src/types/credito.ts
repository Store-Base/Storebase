export interface MovimentoCredito {
  id: number
  /** Data e hora ISO, sem fuso. */
  data: string
  tipo: 'MANUAL' | 'DEVOLUCAO' | 'VENDA' | 'CANCELAMENTO' | 'INDICACAO'
  /** Negativo quando o cliente gastou. */
  valor: number
  vendaId: number | null
  devolucaoId: number | null
  funcionario: string
  observacao: string | null
}

/** Saldo a favor do cliente, para gastar na loja. */
export interface CreditoCliente {
  saldo: number
  /** Saldo máximo. Nulo quando não há limite. */
  limite: number | null
  movimentos: MovimentoCredito[]
}

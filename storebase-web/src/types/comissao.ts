export interface Comissao {
  id: number
  ordemId: number
  usuarioId: number
  profissional: string
  cliente: string
  baseServico: number
  valorServico: number
  basePeca: number
  valorPeca: number
  total: number
  criadaEm: string
  contaPagarId: number | null
  pago: boolean
  canceladaEm: string | null
  motivo: string | null
}

export interface RegraComissao {
  usuarioId: number
  profissional: string
  percentualServico: number
  percentualPeca: number
}

export interface ComissaoServico {
  servicoId: number
  servico: string
  /** Nulo: vale o do profissional. */
  percentual: number | null
}

export interface RegrasComissao {
  profissionais: RegraComissao[]
  servicos: ComissaoServico[]
}

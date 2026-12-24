import type { ItemEstoque } from './estoque'

export interface ResumoAdministrador {
  vendasHojeQtd: number
  vendasHojeTotal: number
  totalClientes: number
  totalFuncionarios: number
  alertasCriticos: number
  alertasBaixos: number
  alertasEstoque: number
  orcamentosAbertos: number
  valorOrcamentosAbertos: number
  /** Apesar do nome, a API soma todas as vendas, sem filtrar o mês. */
  totalVendasMes: number
}

export interface ResumoVendedor {
  vendasHojeQtd: number
  vendasHojeTotal: number
  totalVendasQtd: number
  /** Apesar do nome, a API soma todas as vendas do vendedor, sem filtrar o mês. */
  totalVendasMes: number
  totalClientes: number
  meusOrcamentosAbertos: number
}

export type AlertaEstoque = Omit<ItemEstoque, 'categoria' | 'estoqueMinimo'>

export interface ResumoEstoque {
  totalProdutos: number
  produtosCriticos: number
  produtosBaixos: number
  produtosOK: number
  valorTotalEstoque: number
  alertas: AlertaEstoque[]
}

export interface VendasPeriodo {
  quantidade: number
  total: number
  ticketMedio: number
  /** Datas em AAAA-MM-DD. Dia sem venda não vem na lista. */
  porDia: { data: string; quantidade: number; total: number }[]
}

export interface VendaResumo {
  id: number
  clienteNome: string
  funcionarioNome: string
  total: number
  formaPagamento: string | null
  /** AAAA-MM-DD hh:mm:ss. */
  dataHora: string
}

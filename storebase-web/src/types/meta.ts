import type { Cargo } from './funcionario'

export interface AndamentoMeta {
  /** Nulo sem meta. */
  valor: number | null
  /** Sem as vendas canceladas e sem o devolvido. */
  vendido: number
}

export interface MetaFuncionario extends AndamentoMeta {
  id: number
  nome: string
  cargo: Cargo
  ativo: boolean
}

export interface MetasDoMes {
  /** AAAA-MM. */
  mes: string
  loja: AndamentoMeta
  /** Os ativos e quem mais tiver meta ou venda no mês. Os vendedores vêm primeiro. */
  funcionarios: MetaFuncionario[]
}

/** Só a de quem está no sistema, no mês atual. */
export interface MinhaMeta extends AndamentoMeta {
  mes: string
}

/** Valor nulo tira a meta. */
export interface MetasEntrada {
  loja: number | null
  funcionarios: { id: number; valor: number | null }[]
}

import type { Cliente } from './cliente'
import type { MovimentoCredito } from './credito'
import type { ContaReceber } from './financeiro'
import type { StatusOrcamento } from './orcamento'
import type { StatusOrdem } from './ordem'
import type { Venda } from './venda'

export interface ResumoFicha {
  /** Sem as canceladas. */
  compras: number
  totalComprado: number
  ultimaCompra: string | null
  /** Nulos para quem não vê contas a receber. */
  emAberto: number | null
  vencido: number | null
  saldoCredito: number
  limiteCredito: number | null
}

/** A parte de uma tela que a pessoa não tem vem nula. */
export interface FichaCliente {
  cliente: Cliente
  resumo: ResumoFicha
  compras: Venda[]
  contas: ContaReceber[] | null
  credito: MovimentoCredito[]
  orcamentos:
    | { id: number; data: string; total: number; status: StatusOrcamento; validoAte: string | null }[]
    | null
  ordens:
    | { id: number; abertaEm: string; equipamento: string; status: StatusOrdem; total: number }[]
    | null
}

export interface ResumoClienteAnalise {
  id: number
  nome: string
  cpf: string | null
  email: string | null
  telefone: string | null
  celular: string | null
  compras: number
}

export interface AnaliseClientes {
  analisados: number
  pendencias: { cliente: ResumoClienteAnalise; problemas: string[] }[]
  parecidos: { primeiro: ResumoClienteAnalise; segundo: ResumoClienteAnalise; motivos: string[] }[]
}

export type ParteCliente =
  | 'NOME'
  | 'DOCUMENTO'
  | 'EMAIL'
  | 'TELEFONE'
  | 'CELULAR'
  | 'ENDERECO'
  | 'FISCAL'

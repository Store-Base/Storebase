import type { Venda } from './venda'

export interface Cliente {
  id: number
  nome: string
  cpf: string
  email: string
  endereco: string | null
  telefone: string | null
  observacoes: string | null
  ativo: boolean
  /** Vem vazio nas listagens. Para as compras, use listarHistoricoCliente. */
  historicoCompras: Venda[]
}

export interface ClienteEntrada {
  nome: string
  cpf: string
  email: string
  endereco?: string | null
  telefone?: string | null
  observacoes?: string | null
}

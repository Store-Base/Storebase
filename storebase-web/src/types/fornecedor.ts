export interface Fornecedor {
  id: number
  nome: string
  /** CPF ou CNPJ sem máscara. */
  documento: string | null
  telefone: string | null
  email: string | null
  /** Quem atende a loja. */
  contato: string | null
  observacao: string | null
  ativo: boolean
}

export type FornecedorEntrada = Omit<Fornecedor, 'id'>

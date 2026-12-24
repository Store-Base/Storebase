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
  inscricaoEstadual?: string | null
  cep?: string | null
  logradouro?: string | null
  numero?: string | null
  bairro?: string | null
  cidade?: string | null
  uf?: string | null
  codigoIbge?: string | null
}

export type FornecedorEntrada = Omit<Fornecedor, 'id'>

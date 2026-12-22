import type { Venda } from './venda'

/** Campos separados. Nulos no cliente antigo, que só tem o texto em endereco. */
export interface EnderecoCliente {
  /** 8 dígitos, sem máscara. */
  cep: string | null
  logradouro: string | null
  numero: string | null
  complemento: string | null
  bairro: string | null
  cidade: string | null
  uf: string | null
  codigoIbge: string | null
}

export interface Cliente extends EnderecoCliente {
  id: number
  nome: string
  /** CPF (11 caracteres) ou CNPJ (14), sem máscara. */
  cpf: string
  email: string
  /** Montado pelo servidor a partir dos campos separados. */
  endereco: string | null
  telefone: string | null
  celular: string | null
  /** Campo indIEDest da NF-e: 1, 2 ou 9. Nulo quando ninguém informou. */
  indicadorIe: number | null
  /** Letras e números, sem pontuação. */
  inscricaoEstadual: string | null
  orgaoPublico: boolean
  observacoes: string | null
  /** Só leitura: muda por lançamento, venda ou devolução. */
  saldoCredito: number
  /** Saldo máximo. Nulo quando não há limite. */
  limiteCredito: number | null
  ativo: boolean
  /** Vem vazio nas listagens. Para as compras, use listarHistoricoCliente. */
  historicoCompras: Venda[]
}

/** Campo opcional vazio vai como texto vazio: nulo faz o servidor manter o que já estava gravado. */
export type ClienteEntrada = {
  [
    campo in
      | 'nome'
      | 'cpf'
      | 'email'
      | 'telefone'
      | 'celular'
      | 'observacoes'
      | 'inscricaoEstadual'
      | keyof EnderecoCliente
  ]: string
} & Pick<Cliente, 'indicadorIe' | 'orgaoPublico'>

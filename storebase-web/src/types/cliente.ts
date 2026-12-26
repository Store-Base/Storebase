import type { RegimeTributario } from './emitente'
import type { Preferencia } from './relacionamento'
import type { Venda } from './venda'

export type AtividadeCliente =
  | 'CONSUMIDOR'
  | 'COMERCIO'
  | 'INDUSTRIA'
  | 'SERVICOS'
  | 'PRODUTOR_RURAL'
  | 'OUTRA'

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
  atividade: AtividadeCliente | null
  /** 7 dígitos, sem pontuação. */
  cnae: string | null
  regimeTributario: RegimeTributario | null
  finalidadeCompra: 'CONSUMO' | 'REVENDA' | null
  inscricaoMunicipal: string | null
  observacoes: string | null
  /** Só leitura: muda por lançamento, venda ou devolução. */
  saldoCredito: number
  /** Saldo máximo. Nulo quando não há limite. */
  limiteCredito: number | null
  ativo: boolean
  dataNascimento: string | null
  /** Falso: não recebe mensagem de aniversário nem de volta. */
  aceitaMensagens: boolean
  /** Só leitura: muda na tela de grupos. */
  grupoId: number | null
  /** Só vem ao abrir um cliente. */
  preferencias: Preferencia[] | null
  /** Vem vazio nas listagens. As compras vêm pela ficha do cliente. */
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
      | 'dataNascimento'
      | 'inscricaoEstadual'
      | 'inscricaoMunicipal'
      | 'atividade'
      | 'cnae'
      | 'regimeTributario'
      | 'finalidadeCompra'
      | keyof EnderecoCliente
  ]: string
} & Pick<Cliente, 'indicadorIe' | 'orgaoPublico'> & {
    aceitaMensagens: boolean
    /** Nulo mantém o que está gravado. */
    preferencias: Pick<Preferencia, 'campoId' | 'valor'>[] | null
  }

/** Endereço extra do cliente, escolhido no pedido. */
export interface EnderecoExtra {
  id: number
  nome: string
  cep: string | null
  logradouro: string
  numero: string | null
  complemento: string | null
  bairro: string | null
  cidade: string | null
  uf: string | null
  codigoIbge: string | null
}

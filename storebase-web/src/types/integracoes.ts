/** O que liga o sistema a serviços de fora. */
export interface ChavesIntegracoes {
  cep: boolean
  cnpj: boolean
  mapas: boolean
  contatos: boolean
  feriados: boolean
  isbn: boolean
  ddd: boolean
  mapaBrasil: boolean
  expectativas: boolean
  indices: boolean
}

export interface EmpresaCnpj {
  cnpj: string
  razaoSocial: string
  nomeFantasia: string
  situacao: string
  cep: string
  logradouro: string
  numero: string
  complemento: string
  bairro: string
  cidade: string
  uf: string
  codigoIbge: string
  telefone: string
  email: string
}

export interface Feriado {
  id: number | null
  /** AAAA-MM-DD */
  data: string
  nome: string
  local: boolean
  todoAno: boolean
}

export interface ConfiguracaoVencimentos {
  adiarVencimento: boolean
  carnaval: boolean
}

export interface CalendarioFeriados {
  configuracao: ConfiguracaoVencimentos
  anos: number[]
  locais: Feriado[]
}

export interface QuantosContatos {
  clientes: number
  fornecedores: number
}

export interface PedidoContatos {
  clientes: boolean
  fornecedores: boolean
  endereco: boolean
}

export interface PedidoPacote {
  /** AAAA-MM */
  mes: string
  nomes: boolean
  xml: boolean
}

export interface SituacaoTelegram {
  ligado: boolean
  temToken: boolean
  chatId: string | null
  hora: number
  vendas: boolean
  contas: boolean
  estoque: boolean
  backup: boolean
  nomes: boolean
  ultimoEnvio: string | null
  ultimoErro: string | null
}

export type EntradaTelegram = Omit<SituacaoTelegram, 'temToken' | 'ultimoEnvio' | 'ultimoErro' | 'chatId'> & {
  /** Vazio mantém o que está gravado. */
  token: string
  chatId: string
}

export interface ConversaTelegram {
  id: string
  nome: string
}

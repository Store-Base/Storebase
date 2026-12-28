export type TipoCadastro = 'PRODUTO' | 'CLIENTE'

export interface ConfiguracaoCadastro {
  produtoPorEmpresa: boolean
  clientePorEmpresa: boolean
  empresas: number
}

export interface VersaoCadastro {
  empresaId: number
  empresa: string
  nome: string
  detalhe: string
}

export interface ConflitoCadastro {
  chave: string
  diferencas: string[]
  versoes: VersaoCadastro[]
}

export interface ConferenciaCadastro {
  total: number
  novos: number
  conflitos: ConflitoCadastro[]
  parecidos: { nome: string; chaves: string[] }[]
  impedimentos: string[]
}

export interface EscolhaCadastro {
  chave: string
  empresaId: number
  separar: boolean
}

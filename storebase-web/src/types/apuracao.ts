export type ImpostoApurado =
  | 'ICMS'
  | 'ICMS_ST'
  | 'DIFAL'
  | 'IPI'
  | 'ISS'
  | 'PIS'
  | 'COFINS'
  | 'CBS'
  | 'IBS'
  | 'IS'

export interface ParcelaApuracao {
  origem: string
  credito: boolean
  valor: number
}

export interface LinhaApuracao {
  imposto: ImpostoApurado
  nome: string
  debitos: number
  creditos: number
  saldoAnterior: number
  recolher: number
  credorTransportar: number
  noSimples: boolean
  estimativa: boolean
  parcelas: ParcelaApuracao[]
}

export interface AjusteApuracao {
  id: number
  competencia: string
  imposto: ImpostoApurado
  credito: boolean
  valor: number
  descricao: string
  origem: string
  usuario: string | null
}

export interface ApuracaoMes {
  competencia: string
  regime: string | null
  totalRecolher: number
  linhas: LinhaApuracao[]
  ajustes: AjusteApuracao[]
  retido: { irrf: number; csll: number; inss: number; iss: number }
  avisos: string[]
}

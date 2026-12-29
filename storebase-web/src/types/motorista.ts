export interface DocumentoMotorista {
  nome: string
  validade: string
}

export type PrazoMotorista = 'EM_DIA' | 'A_VENCER' | 'VENCIDO'

interface Habilitacao {
  nome: string
  categoria: string
  validade: string
  ear: boolean
  ativo: boolean
}

export interface ResumoMotorista extends Habilitacao {
  id: number
  finalCnh: string
  primeiro: DocumentoMotorista
  prazo: PrazoMotorista
}

export interface DadosMotorista extends Habilitacao {
  cpf: string
  telefone: string | null
  cnh: string
  documentos: DocumentoMotorista[]
}

export interface Motorista extends DadosMotorista {
  id: number
  revisao: number
}

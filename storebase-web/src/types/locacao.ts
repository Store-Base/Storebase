export type SituacaoLocacao = 'RESERVADA' | 'RETIRADA' | 'DEVOLVIDA' | 'CANCELADA'
export type AcaoLocacao = 'RESERVADA' | 'REAGENDADA' | 'RETIRADA' | 'PRORROGADA' | 'DEVOLVIDA' | 'CANCELADA'

export interface ItemLocacao {
  id: number
  codigo: string
  nome: string
  categoria: string | null
  descricao: string | null
  diaria: number
  ativo: boolean
  revisao: number
  ocupado: boolean
}
export type EntradaItemLocacao = Omit<ItemLocacao, 'id' | 'revisao' | 'ocupado'> & { revisao?: number }
export interface DisponibilidadeLocacao {
  id: number
  codigo: string
  nome: string
  diaria: number
  disponivel: boolean
}
export interface ClienteLocacao { id: number; nome: string }
export interface EntradaLocacao {
  itemId: number
  clienteId: number
  inicio: string
  fim: string
  caucao: number
  observacoes: string | null
}
export interface Locacao extends EntradaLocacao {
  id: number
  itemCodigo: string
  itemNome: string
  clienteNome: string
  diaria: number
  valorPrevisto: number
  situacao: SituacaoLocacao
  retiradaEm: string | null
  encerradaEm: string | null
  valorAdicional: number
  registradaEm: string
  revisao: number
}
export interface AndamentoLocacao {
  acao: Exclude<AcaoLocacao, 'RESERVADA'>
  inicio?: string
  fim?: string
  detalhe: string
  valorAdicional?: number
  revisao: number
}
export interface EventoLocacao {
  id: number
  acao: AcaoLocacao
  situacao: SituacaoLocacao
  inicio: string
  fim: string
  detalhe: string | null
  valorAdicional: number
  registradaEm: string
  usuario: string | null
}
export interface RegistroLocacao {
  locacao: Locacao
  atrasada: boolean
  reservaExpirada: boolean
}
export interface PainelLocacao {
  registros: RegistroLocacao[]
  resumo: {
    reservadas: number
    retiradas: number
    atrasadas: number
    expiradas: number
    devolvidas: number
    canceladas: number
    valorPrevistoEmAberto: number
  }
}

export type MomentoVistoria = 'ENTRADA' | 'SAIDA'
export type SituacaoVistoria = 'OK' | 'PROBLEMA' | 'NAO_VISTO'

export interface ItemVistoria {
  texto: string
  situacao: SituacaoVistoria
  observacao: string | null
}

export interface Vistoria {
  id: number
  momento: MomentoVistoria
  observacoes: string | null
  criadaEm: string
  criadaPor: string
  assinante: string | null
  assinatura: string | null
  assinadaEm: string | null
  itens: ItemVistoria[]
  fotos: { id: number; imagem: string; legenda: string | null }[]
}

export interface VistoriaEntrada {
  momento: MomentoVistoria
  observacoes: string
  itens: ItemVistoria[]
}

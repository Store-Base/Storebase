export interface MotivoPerda {
  id: number
  nome: string
  /** Desativado, sai da escolha e continua nos orçamentos que já o usam. */
  ativo: boolean
}

export interface RelatorioVendasPerdidas {
  motivos: { motivo: string; quantidade: number; valor: number }[]
  orcamentos: {
    id: number
    perdidoEm: string
    cliente: string
    vendedor: string | null
    motivo: string
    observacao: string | null
    valor: number
  }[]
  quantidade: number
  valor: number
  /** Orçamentos feitos no período e o que aconteceu com eles. */
  feitos: number
  convertidos: number
  perdidos: number
  abertos: number
}

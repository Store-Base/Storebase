export type TipoManutencao = 'PREVENTIVA' | 'CORRETIVA'
export type SituacaoManutencao = 'PROGRAMADA' | 'EM_ANDAMENTO' | 'CONCLUIDA' | 'CANCELADA'
export type PrazoManutencao = 'SEM_PRAZO' | 'NO_PRAZO' | 'PROXIMA' | 'VENCIDA' | 'ENCERRADA'

export interface EntradaManutencao {
  veiculoId: number
  tipo: TipoManutencao
  situacao: Exclude<SituacaoManutencao, 'CANCELADA'>
  servico: string
  oficina: string | null
  dataPrevista: string | null
  kmPrevisto: number | null
  dataInicio: string | null
  dataConclusao: string | null
  kmRealizado: number | null
  valorPrevisto: number | null
  pecas: number
  maoObra: number
  outros: number
  comprovante: string | null
  observacoes: string | null
  revisao?: number
}

export interface ManutencaoFrota extends Omit<EntradaManutencao, 'situacao' | 'revisao'> {
  id: number
  placa: string
  numeroFrota: string
  kmAtual: number
  veiculoAtivo: boolean
  situacao: SituacaoManutencao
  total: number
  canceladoEm: string | null
  motivoCancelamento: string | null
  revisao: number
}

export interface VeiculoManutencao {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  km: number
  ativo: boolean
}

export interface ItemManutencao {
  manutencao: ManutencaoFrota
  prazo: PrazoManutencao
}

export interface PainelManutencao {
  registros: ItemManutencao[]
  resumo: {
    programadas: number
    emAndamento: number
    vencidas: number
    proximas: number
    concluidas: number
    total: number
    pecas: number
    maoObra: number
    outros: number
  }
}

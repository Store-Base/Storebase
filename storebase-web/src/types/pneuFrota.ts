export type CondicaoPneu = 'BOM' | 'ATENCAO' | 'SUBSTITUIR'
export type SituacaoPneu = 'ESTOQUE' | 'INSTALADO' | 'DESCARTADO'
export type AlertaPneu = 'NORMAL' | 'ATENCAO' | 'SUBSTITUIR' | 'ENCERRADO'
export type AcaoPneu = 'CADASTRO' | 'EDICAO' | 'INSPECAO' | 'INSTALACAO' | 'RETIRADA' | 'RODIZIO' | 'DESCARTE'

export interface PneuFrota {
  id: number
  codigo: string
  marca: string
  medida: string
  sulcoMm: number
  limiteSulcoMm: number
  condicao: CondicaoPneu
  situacao: SituacaoPneu
  veiculoId: number | null
  placa: string | null
  numeroFrota: string | null
  kmVeiculo: number | null
  veiculoAtivo: boolean
  posicao: string | null
  kmInstalacao: number | null
  kmAcumulado: number
  kmTotal: number
  observacoes: string | null
  descartadoEm: string | null
  motivoDescarte: string | null
  revisao: number
}
export interface EntradaPneu {
  codigo: string
  marca: string
  medida: string
  limiteSulcoMm: number
  observacoes: string | null
  sulcoMm?: number
  condicao?: CondicaoPneu
  kmInicial?: number
  revisao?: number
}
export interface InspecaoPneu {
  sulcoMm: number
  condicao: CondicaoPneu
  detalhe: string | null
  revisao: number
}
export interface InstalacaoPneu {
  veiculoId: number
  posicao: string
  detalhe: string | null
  revisao: number
}
export interface RodizioPneu {
  posicao: string
  outroPneuId: number | null
  revisaoOutro: number | null
  detalhe: string | null
  revisao: number
}
export interface VeiculoPneu {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  km: number
  ativo: boolean
  emViagem: boolean
}
export interface EventoPneu {
  id: number
  acao: AcaoPneu
  veiculoId: number | null
  placa: string | null
  posicaoAnterior: string | null
  posicaoNova: string | null
  kmVeiculo: number | null
  kmTotal: number
  sulcoMm: number
  condicao: CondicaoPneu
  detalhe: string | null
  usuario: string | null
  registradaEm: string
}
export interface ItemPneu { pneu: PneuFrota; alerta: AlertaPneu }
export interface PainelPneus {
  registros: ItemPneu[]
  resumo: { estoque: number; instalados: number; descartados: number; atencao: number; substituir: number }
}

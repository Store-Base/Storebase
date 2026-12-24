import type { FiltroQuadro } from '../utils/quadro'

export type Recorte =
  | 'HOJE'
  | 'ULTIMOS_7'
  | 'ULTIMOS_30'
  | 'ESTE_MES'
  | 'MES_PASSADO'
  | 'ESTE_ANO'
  | 'ANO_PASSADO'
  | 'FIXO'

/** O que cada relatório guarda. Os campos que não valem para ele ficam de fora. */
export interface FiltrosFavorito {
  empresaId?: number
  recorte?: Recorte
  dataInicio?: string
  dataFim?: string
  /** Anos em relação ao atual (0 é este ano) ou o ano fixo. */
  anosAtras?: number
  ano?: number
  produtoId?: number
  busca?: string
  comItens?: boolean
  /** DRE: meses em relação ao atual, ou os meses fixos. */
  deAtras?: number
  ateAtras?: number
  de?: string
  ate?: string
  base?: 'faturamento' | 'pagamento'
  /** Comparativo: empresas desmarcadas. */
  fora?: number[]
  /** Quadro de tarefas: a visão e os filtros. */
  quadro?: { visao: string; filtro: Partial<FiltroQuadro> }
}

export interface Favorito {
  id: number
  tela: string
  nome: string
  filtros: FiltrosFavorito
}

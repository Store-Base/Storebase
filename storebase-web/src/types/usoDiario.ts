import type { ValorAuditoria } from './auditoria'

export type TipoRegistro =
  | 'PRODUTO'
  | 'CLIENTE'
  | 'FORNECEDOR'
  | 'VENDA'
  | 'ORCAMENTO'
  | 'ORDEM'
  | 'PEDIDO_COMPRA'

export interface Recente {
  tipo: TipoRegistro
  id: number
  titulo: string
  detalhe: string | null
}

export interface MudancaConfiguracao {
  id: number
  data: string
  funcionario: string | null
  configuracao: string
  campos: { campo: string; antes: ValorAuditoria; depois: ValorAuditoria; secreto: boolean }[]
  motivo: string | null
  podeVoltar: boolean
}

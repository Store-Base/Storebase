import type { EntregaFrota } from './entregaFrota'

export type EtapaRastreamento = 'EM_TRANSITO' | 'PROXIMO_DESTINO' | 'NO_DESTINO' | 'OCORRENCIA'
export type FonteRastreamento = 'MANUAL' | 'DISPOSITIVO'
export interface EntradaRastreamento {
  etapa: EtapaRastreamento
  uf: string
  cidade: string
  latitude: number | null
  longitude: number | null
  fonte: FonteRastreamento
  observacoes: string | null
  revisaoEntrega: number
}
export interface PosicaoEntrega extends Omit<EntradaRastreamento, 'revisaoEntrega'> {
  id: number
  entregaId: number
  despachoId: number
  saidaId: number | null
  registradaEm: string
  usuario: string | null
  canceladaEm: string | null
  motivoCancelamento: string | null
}
export interface LinkRastreamento { expiraEm: string; ativo: boolean }
export interface LinkCriado { token: string; expiraEm: string }
export interface ItemRastreamento { entrega: EntregaFrota; ultimaPosicao: PosicaoEntrega | null; link: LinkRastreamento | null }
export interface PainelRastreamento {
  registros: ItemRastreamento[]
  resumo: { emRota: number; semPosicaoEmRota: number; ocorrenciasEmRota: number; linksAtivos: number }
}
export interface RastreamentoPublico {
  situacao: string
  previsao: string
  historico: { tipo: string; registradaEm: string }[]
}

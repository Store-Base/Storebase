import type { StatusOrdem } from './ordem'
export type CombustivelOficina = 'VAZIO' | 'UM_QUARTO' | 'METADE' | 'TRES_QUARTOS' | 'CHEIO' | 'NAO_VERIFICADO'
export type ConferenciaOficina = 'OK' | 'ATENCAO' | 'NAO_VERIFICADO'
export interface VeiculoOficina {
  id: number
  clienteId: number
  cliente: string
  placa: string
  marcaModelo: string
  ano: number | null
  km: number
  observacoes: string | null
  revisaoData: string | null
  revisaoKm: number | null
  ativo: boolean
  revisao: number
  revisaoPendente: boolean
  emAtendimento: boolean
}
export type EntradaVeiculoOficina = Omit<VeiculoOficina, 'id' | 'cliente' | 'revisao' | 'revisaoPendente' | 'emAtendimento'> & { revisao?: number }
export interface EntradaAtendimentoOficina {
  veiculoId: number
  kmEntrada: number
  combustivel: CombustivelOficina
  carroceria: ConferenciaOficina
  pneus: ConferenciaOficina
  luzes: ConferenciaOficina
  vistoria: string | null
  defeito: string
  tecnicoId: number | null
  previsao: string | null
}
export interface AtendimentoOficina extends Omit<EntradaAtendimentoOficina, 'tecnicoId'> {
  ordemId: number
  placa: string
  marcaModelo: string
  cliente: string
  recebidoPor: string
  recebidoEm: string
  tecnico: string | null
  status: StatusOrdem
  aprovacao: 'PENDENTE' | 'APROVADO' | 'RECUSADO'
  encerradaEm: string | null
  total: number
  garantiaAte: string | null
}
export interface PainelOficina {
  atendimentos: AtendimentoOficina[]
  abertas: number
  prontas: number
  atrasadas: number
  aguardandoAprovacao: number
  revisoesPendentes: number
}

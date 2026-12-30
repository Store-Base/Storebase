export type SituacaoSaida = 'EM_VIAGEM' | 'RETORNADA' | 'CANCELADA'
export type NivelCombustivel = 'VAZIO' | 'UM_QUARTO' | 'MEIO' | 'TRES_QUARTOS' | 'CHEIO'
export type PrazoSaida = 'SEM_PREVISAO' | 'NO_PRAZO' | 'ATRASADA' | 'ENCERRADA'

export interface EntradaSaida {
  veiculoId: number
  motoristaId: number
  reservaId?: number | null
  destino: string
  finalidade: string | null
  retornoPrevisto: string | null
  kmSaida: number
  combustivelSaida: NivelCombustivel
  avariasSaida: string | null
  observacoes: string | null
}

export interface EdicaoSaida {
  destino: string
  finalidade: string | null
  retornoPrevisto: string | null
  avariasSaida: string | null
  observacoes: string | null
  revisao: number
}

export interface RetornoSaida {
  kmRetorno: number
  combustivelRetorno: NivelCombustivel
  avariasRetorno: string | null
  observacoes: string | null
  revisao: number
}

export interface SaidaVeiculo {
  id: number
  veiculoId: number
  placa: string
  numeroFrota: string
  kmAtual: number
  motoristaId: number
  motoristaNome: string
  situacao: SituacaoSaida
  destino: string
  finalidade: string | null
  saidaEm: string
  retornoPrevisto: string | null
  kmSaida: number
  combustivelSaida: NivelCombustivel
  avariasSaida: string | null
  retornoEm: string | null
  kmRetorno: number | null
  combustivelRetorno: NivelCombustivel | null
  avariasRetorno: string | null
  kmRodados: number | null
  observacoes: string | null
  canceladoEm: string | null
  motivoCancelamento: string | null
  revisao: number
}

export interface VeiculoSaida {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  km: number
  situacao: 'DISPONIVEL' | 'MANUTENCAO' | 'INATIVO'
  emViagem: boolean
}

export interface MotoristaSaida {
  id: number
  nome: string
  categoria: string
  validade: string
  ativo: boolean
  emViagem: boolean
}

export interface ReservaOpcao {
  id: number
  veiculoId: number
  motoristaId: number
  inicio: string
  fim: string
  destino: string
  finalidade: string | null
}

export interface OpcoesSaida {
  veiculos: VeiculoSaida[]
  motoristas: MotoristaSaida[]
  reservas: ReservaOpcao[]
}

export interface ItemSaida {
  saida: SaidaVeiculo
  prazo: PrazoSaida
  minutos: number
}

export interface PainelSaidas {
  registros: ItemSaida[]
  resumo: { emViagem: number; atrasadas: number; retornadas: number; kmRodados: number; comAvarias: number }
}

export type OrigemFipe = 'MANUAL' | 'BRASILAPI'

export interface VeiculoCusto {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  anoModelo: number | null
  combustivel: string | null
  km: number
  situacao: 'DISPONIVEL' | 'MANUTENCAO' | 'INATIVO'
}

export interface CustoVeiculo {
  posicao: number
  veiculoId: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  situacao: string
  kmAtual: number
  abastecimentos: number
  litros: number
  combustivel: number
  manutencoes: number
  pecas: number
  maoObra: number
  outros: number
  manutencao: number
  operacional: number
  participacao: number
  kmRodados: number
  custoPorKm: number | null
  fipeAnterior: number | null
  fipeAtual: number | null
  mesReferenciaFipe: string | null
  variacaoFipe: number | null
  desvalorizacaoFipe: number
}

export interface AvaliacaoFipe {
  id: number
  veiculoId: number
  placa: string
  numeroFrota: string
  codigoFipe: string | null
  mesReferencia: string
  dataReferencia: string
  valor: number
  origem: OrigemFipe
  observacoes: string | null
  canceladoEm: string | null
  motivoCancelamento: string | null
  revisao: number
}

export interface EntradaFipe {
  veiculoId: number
  codigoFipe: string | null
  mesReferencia: string
  dataReferencia: string
  valor: number
  origem: OrigemFipe
  observacoes: string | null
}

export interface CotacaoFipe {
  codigoFipe: string
  marca: string
  modelo: string
  anoModelo: number
  combustivel: string
  mesReferencia: string
  valor: number
}

export interface MesCusto {
  mes: string
  combustivel: number
  manutencao: number
  operacional: number
  kmRodados: number
  custoPorKm: number | null
}

export interface PainelCustosFrota {
  registros: CustoVeiculo[]
  evolucao: MesCusto[]
  avaliacoes: AvaliacaoFipe[]
  resumo: {
    combustivel: number
    manutencao: number
    pecas: number
    maoObra: number
    outros: number
    operacional: number
    litros: number
    abastecimentos: number
    manutencoes: number
    kmRodados: number
    custoPorKm: number | null
    fipeAtualTotal: number
    desvalorizacaoFipe: number
    avaliadosFipe: number
  }
}

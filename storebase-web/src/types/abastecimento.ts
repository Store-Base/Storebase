export interface VeiculoAbastecimento {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  km: number
  combustivel: string | null
  tanqueLitros: number | null
  ativo: boolean
}

export interface OpcoesAbastecimento {
  veiculos: VeiculoAbastecimento[]
  motoristas: { id: number; nome: string }[]
}

export interface DadosAbastecimento {
  veiculoId: number
  motoristaId: number | null
  data: string
  km: number
  combustivel: string
  litros: number
  precoLitro: number
  tanqueCheio: boolean
  posto: string
  comprovante: string | null
  observacoes: string | null
}

export interface Abastecimento extends DadosAbastecimento {
  id: number
  motorista: string | null
  total: number
  canceladoEm: string | null
  motivoCancelamento: string | null
}

export interface HistoricoAbastecimento {
  registros: Abastecimento[]
  resumo: {
    quantidade: number
    litros: number
    gasto: number
    precoMedio: number | null
    kmMedidos: number
    litrosMedidos: number
    ciclos: number
    kmPorLitro: number | null
    custoPorKm: number | null
  }
}

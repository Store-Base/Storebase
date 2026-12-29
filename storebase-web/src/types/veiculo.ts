export type SituacaoVeiculo = 'DISPONIVEL' | 'MANUTENCAO' | 'INATIVO'

export interface Veiculo {
  id: number
  revisao: number
  placa: string
  numeroFrota: string
  tipo: string
  marcaModelo: string
  km: number
  situacao: SituacaoVeiculo
  anoFabricacao: number | null
  anoModelo: number | null
  chassi: string | null
  renavam: string | null
  localizacao: string | null
  combustivel: string | null
  tanqueLitros: number | null
  pbtKg: number | null
  taraKg: number | null
  observacoes: string | null
}

export type DadosVeiculo = Omit<Veiculo, 'id' | 'revisao'>

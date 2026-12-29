export interface EntradaPosicao {
  veiculoId: number
  uf: string
  cidade: string
  endereco: string | null
  latitude: number | null
  longitude: number | null
  observacoes: string | null
}
export interface PosicaoFrota extends EntradaPosicao {
  id: number
  registradaEm: string
  canceladaEm: string | null
  motivoCancelamento: string | null
}
export interface VeiculoMapa {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  situacao: 'DISPONIVEL' | 'MANUTENCAO' | 'INATIVO'
  localCadastro: string | null
  destinoViagem: string | null
  saidaEm: string | null
  ultimaPosicao: PosicaoFrota | null
}

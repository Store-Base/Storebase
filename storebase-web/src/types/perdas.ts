export interface MotivoPerda {
  id: number
  nome: string
  ativo: boolean
  /** Usado pela diferença de inventário. */
  inventario: boolean
}

export interface ConfiguracaoPerdas {
  /** Acima deste valor pede a senha do gerente; nulo não pede. */
  limiteSenha: number | null
  inventarioViraPerda: boolean
}

export interface Perda {
  id: number
  data: string
  produtoId: number
  produto: string
  quantidade: number
  custoUnitario: number
  valor: number
  motivo: string
  observacao: string | null
  temFoto: boolean
  usuario: string
  autorizador: string | null
  inventarioId: number | null
  estornadaEm: string | null
  estornadaPor: string | null
  motivoEstorno: string | null
}

export interface TotalPerda {
  rotulo: string
  registros: number
  quantidade: number
  valor: number
}

export interface AnalisePerdas {
  valor: number
  porMotivo: TotalPerda[]
  porProduto: TotalPerda[]
  porFuncionario: TotalPerda[]
}

export type SituacaoBoleto =
  | 'EMITIDO'
  | 'VENCIDO'
  | 'PAGO'
  | 'ESTORNADO'
  | 'CANCELADO'
  | 'ENCERRADO'

export interface Boleto {
  id: number
  nossoNumero: number
  contaReceberId: number
  contaBancariaId: number
  conta: string
  clienteId: number
  cliente: string
  documento: string | null
  endereco: string | null
  descricao: string
  valor: number
  vencimento: string
  multa: number
  jurosMes: number
  desconto: number
  descontoAte: string | null
  instrucoes: string | null
  emitidoEm: string
  pagoEm: string | null
  remessaId: number | null
  situacao: SituacaoBoleto
  multaHoje: number
  jurosHoje: number
  descontoHoje: number
  aPagar: number
  codigoBarras: string
  linhaDigitavel: string
}

export interface CondicoesBoleto {
  multa: number
  jurosMes: number
  desconto: number
  descontoDias: number
  instrucoes: string | null
}

export interface Remessa {
  id: number
  contaBancariaId: number
  conta: string
  criadaEm: string
  boletos: number
  total: number
  pagos: number
}

export interface ArquivoCnab {
  remessaId: number
  nome: string
  conteudo: string
}

export interface Retorno {
  linhas: {
    nossoNumero: number
    cliente: string | null
    resultado: 'BAIXADO' | 'REGISTRADO' | 'IGNORADO'
    motivo: string | null
    valor: number
  }[]
  baixados: number
  total: number
}

export interface Equilibrio {
  mes: string
  mesDaMargem: string
  receita: number
  variaveis: number
  fixos: number
  margem: number | null
  pontoMensal: number | null
  pontoDiario: number | null
  diasDeVenda: number
  falta: number | null
  faltaPorDia: number | null
  aviso: string | null
}

export type Comportamento = 'RECEITA' | 'VARIAVEL' | 'FIXA' | 'FORA'

export interface TipoNoEquilibrio {
  id: number
  codigo: number
  nome: string
  escolhido: Comportamento | null
  automatico: Comportamento | 'DEDUCAO'
}

export interface ConfiguracaoEquilibrio {
  diasDeVenda: number
  tipos: TipoNoEquilibrio[]
}

export type OrigemGasto = 'PAGAR' | 'CARTAO' | 'BANCO' | 'FIXA'

export interface Parte {
  centroId: number
  percentual: number
}

export interface Centro {
  id: number
  grupoId: number
  grupo: string
  nome: string
  ativo: boolean
}

export interface CadastroDeCentros {
  grupos: { id: number; nome: string }[]
  centros: Centro[]
}

export interface Gasto {
  origem: OrigemGasto
  documentoId: number
  data: string
  descricao: string
  tipo: string
  valor: number
  partes: Parte[]
  padrao: boolean
}

export interface RelatorioDeCentros {
  totais: { centroId: number; grupo: string; centro: string; valor: number }[]
  gastos: Gasto[]
  total: number
  semCentro: number
}

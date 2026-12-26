export interface VendaDoNumero {
  id: number
  data: string
  /** Nulo na venda avulsa. */
  cliente: string | null
  vendedor: string
  subtotal: number
  desconto: number
  impostos: number
  juros: number
  diferenca: number
  /** O total gravado na venda, antes de tirar o devolvido. */
  total: number
  devolvido: number
  quantidade: number
  valorItens: number
  valorRateado: number
}

export type SituacaoPrevisao =
  | 'EM_FALTA'
  | 'COMPRAR_JA'
  | 'COMPRAR_EM_BREVE'
  | 'A_CAMINHO'
  | 'TRANQUILO'
  | 'DADOS_INSUFICIENTES'

export interface Previsao {
  produtoId: number
  nome: string
  codigo: string
  estoque: number
  estoqueMinimo: number
  custo: number
  saidas: number
  diasObservados: number
  diasComSaida: number
  porDia: number | null
  diasRestantes: number | null
  acabaEm: string | null
  fornecedorId: number | null
  fornecedor: string | null
  prazo: number
  origemPrazo: 'INFORMADO' | 'MEDIDO' | 'PADRAO'
  jaPedido: number
  comprar: number | null
  situacao: SituacaoPrevisao
}

export interface Horario {
  /** 1 é segunda e 7 é domingo. */
  dia: number
  hora: number
  quantidade: number
  total: number
}

export interface Vencimento {
  data: string
  tipo: 'RECEBER' | 'CARTAO' | 'PAGAR' | 'FATURA' | 'FIXA'
  entrada: boolean
  descricao: string
  valor: number
  pendente: number
}

export interface DiaFinanceiro {
  data: string
  entradas: number
  saidas: number
  /** Nulo nos dias que já passaram. */
  saldoPrevisto: number | null
  vencimentos: Vencimento[]
}

export interface CalendarioFinanceiro {
  temContas: boolean
  saldoHoje: number
  atrasadoReceber: number
  atrasadoPagar: number
  dias: DiaFinanceiro[]
}

export interface MesComparado {
  mes: number
  total: number
  quantidade: number
  anterior: number
  quantidadeAnterior: number
}

export interface Destaque {
  nome: string
  quantidade: number
  total: number
  anterior: number
}

export interface ResumoAno {
  total: number
  quantidade: number
  ticketMedio: number
  clientes: number
  unidades: number
}

export interface Retrospectiva {
  ano: number
  ate: string
  atual: ResumoAno
  anterior: ResumoAno
  meses: MesComparado[]
  produtos: Destaque[]
  clientes: Destaque[]
}

export interface NotaFornecedor {
  fornecedorId: number
  fornecedor: string
  compras: number
  comprado: number
  devolvido: number
  nota: number | null
  notaPontualidade: number | null
  notaPreco: number | null
  notaDevolucao: number | null
  aumentoMedio: number | null
  percentualDevolvido: number | null
  noPrazo: number
  entregas: { pedidoId: number; previsao: string; recebidoEm: string | null; diasDeAtraso: number }[]
  precos: {
    produto: string
    primeiro: number
    primeiraData: string
    ultimo: number
    ultimaData: string
    variacao: number
  }[]
  devolucoes: { id: number; data: string; valor: number; motivo: string | null }[]
}

export interface ItemValorEstoque {
  nome: string
  codigo: string
  quantidade: number
  custo: number
  total: number
}

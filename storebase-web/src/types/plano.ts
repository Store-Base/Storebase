export interface ContaPlano {
  id: number
  codigo: number
  nome: string
  paiId: number | null
  /** Grupo só organiza; o que não é grupo é um tipo, escolhido nas telas. */
  grupo: boolean
  ativo: boolean
}

export type ContaPlanoEntrada = Omit<ContaPlano, 'id'>

export type SituacaoAutomatica =
  | 'vendaVista'
  | 'vendaPrazo'
  | 'devolucao'
  | 'custoVendido'
  | 'compraMercadoria'
  | 'servico'
  | 'contaReceber'
  | 'contaPagar'
  | 'jurosRecebidos'
  | 'descontoConcedido'
  | 'jurosPagos'
  | 'descontoObtido'

export interface TipoDaForma {
  forma: string
  nome: string
  aPrazo: boolean
  planoContaId: number | null
}

export interface TiposAutomaticos {
  tipos: Record<SituacaoAutomatica, number>
  formas: TipoDaForma[]
}

/** Soma (1) ou subtrai (-1) uma conta do plano ou uma linha de cima, pela posição (de 0). */
export interface TermoDre {
  sinal: 1 | -1
  contaId: number | null
  linha: number | null
}

export interface FormulaDre {
  nome: string
  termos: TermoDre[]
}

export interface Classificacao {
  planoContaId: number | null
  /** "AAAA-MM", ou nulo para o padrão. */
  competencia: string | null
}

export type BaseDre = 'faturamento' | 'pagamento'

export interface LinhaDre {
  nome: string
  contaId: number | null
  codigo: number | null
  nivel: number
  grupo: boolean
  valores: number[]
  total: number
  /** Só nas linhas calculadas: do que ela é feita. */
  termos: TermoDre[] | null
}

export interface Dre {
  meses: string[]
  contas: LinhaDre[]
  linhas: LinhaDre[]
  compras: number[]
}

export interface LancamentoDre {
  data: string
  contaId: number
  valor: number
  origem: 'VENDA' | 'DEVOLUCAO' | 'RECEBER' | 'PAGAR'
  documentoId: number
  descricao: string
}

export interface DespesaFixa {
  id: number
  descricao: string
  fornecedorId: number | null
  fornecedor: string | null
  planoContaId: number
  valor: number
  diaVencimento: number
  /** "AAAA-MM". */
  inicio: string
  fim: string | null
  ativo: boolean
}

export type DespesaFixaEntrada = Omit<DespesaFixa, 'id' | 'fornecedor'>

/** O que o lançamento à mão leva para o DRE. */
export interface TipoEscolhido {
  planoContaId: number | null
  competencia: string
}
